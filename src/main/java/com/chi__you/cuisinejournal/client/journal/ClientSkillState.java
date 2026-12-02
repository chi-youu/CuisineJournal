package com.chi__you.cuisinejournal.client.journal;

import com.chi__you.cuisinejournal.client.ClientJournalState;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Client-side state and frontend/backend contract for the built-in Culinary Talents page.
 *
 * <p>Backend integration hooks:
 * <ul>
 *   <li>Call {@link #accept(Snapshot)} when the server syncs authoritative talent state.</li>
 *   <li>Call {@link #setRequestHandlers(Consumer, Consumer, Runnable)} to bind upgrade (+),
 *       downgrade (-) and reset C2S packets.</li>
 *   <li>Call {@link #clear()} on disconnect (wired from {@link ClientJournalState#clear()}).</li>
 * </ul>
 * Until backend sync is wired, {@link #current()} synthesises an interactive local preview
 * from live {@link ClientJournalState} data.</p>
 */
public final class ClientSkillState {
    public static final String ID_HEALTH = "health";
    public static final String ID_APPETITE = "appetite";
    public static final String ID_MAIN_SLOTS = "main_slots";
    public static final String ID_TEMP_SLOTS = "temp_slots";
    public static final String ID_COOKING_SPEED = "cooking_speed";
    public static final String ID_PERFECT_CHANCE = "perfect_chance";
    public static final String ID_EATING_SPEED = "eating_speed";
    public static final String ID_SATURATION_REGEN = "saturation_regen";
    public static final String ID_TEMP_DURATION = "temp_duration";
    public static final String ID_FOOD_SHIELD = "food_shield";

    public static final double DEFAULT_BUILD_BUDGET_RATIO = 1.55;
    public static final int DEFAULT_LEVEL_CAP = 50;
    public static final double DEFAULT_SPEED_PER_LEVEL = 0.02;
    public static final double DEFAULT_PERFECT_PER_LEVEL = 0.001;
    public static final int DEFAULT_UPGRADE_XP_CAP = 0;
    public static final int DEFAULT_DOWNGRADE_XP_COST = 1;
    public static final int DEFAULT_RESET_XP_COST = 10;

    public enum Group {
        BODY("body"),
        CULINARY("culinary"),
        EXPERIMENTAL("experimental");

        private final String key;
        Group(String key) { this.key = key; }
        public String key() { return key; }
    }

    public enum ValueFormat {
        /** Stored and displayed in HP points (e.g. +2, 20 -> 22). */
        FLAT,
        PERCENT,
        NEGATIVE_PERCENT,
        SECONDS,
        SLOTS,
        /** Hunger and saturation caps increased together (raw food points, e.g. +4, 20 -> 24). */
        DUAL_NUTRITION,
        /** Shield stored and displayed in HP points (4). */
        SHIELD
    }

    public record SkillEntry(
            String id,
            Group group,
            String iconItemId,
            int level,
            int maxLevel,
            double valuePerLevel,
            ValueFormat format,
            int nextCost,
            int refundPoints,
            int requiredCookingLevel,
            boolean requiresStars
    ) {
        /** Compatibility constructor for packets before single-level downgrade refund was synced. */
        public SkillEntry(String id, Group group, String iconItemId, int level, int maxLevel,
                          double valuePerLevel, ValueFormat format, int nextCost,
                          int requiredCookingLevel, boolean requiresStars) {
            this(id, group, iconItemId, level, maxLevel, valuePerLevel, format, nextCost, 0, requiredCookingLevel, requiresStars);
        }

        public boolean maxed() { return level >= maxLevel; }
        public double totalValue() { return level * valuePerLevel; }
        public double nextTotalValue() { return Math.min(maxLevel, level + 1) * valuePerLevel; }
        public int upgradeXpCost(int xpCap) { return maxed() ? 0 : Math.min(Math.max(0, xpCap), Math.max(0, nextCost)); }
    }

    public record Snapshot(
            boolean skillsEnabled,
            boolean levelPassiveEnabled,
            boolean experimentalEnabled,
            boolean valheimMode,
            int totalPoints,
            int spentPoints,
            int upgradeXpCap,
            int downgradeXpCost,
            int resetXpCost,
            int levelCap,
            double speedPerLevel,
            double perfectPerLevel,
            List<SkillEntry> entries,
            boolean authoritative
    ) {
        /** Compatibility constructor for packets before upgrade/downgrade XP cost fields were synced. */
        public Snapshot(boolean skillsEnabled, boolean levelPassiveEnabled, boolean experimentalEnabled,
                        boolean valheimMode, int totalPoints, int spentPoints, int resetXpCost,
                        int levelCap, double speedPerLevel, double perfectPerLevel,
                        List<SkillEntry> entries, boolean authoritative) {
            this(skillsEnabled, levelPassiveEnabled, experimentalEnabled, valheimMode, totalPoints, spentPoints,
                    DEFAULT_UPGRADE_XP_CAP, DEFAULT_DOWNGRADE_XP_COST, resetXpCost,
                    levelCap, speedPerLevel, perfectPerLevel, entries, authoritative);
        }
        public int availablePoints() { return Math.max(0, totalPoints - spentPoints); }

        public int levelBonusSteps(int cookingLevel) {
            return Math.min(Math.max(0, levelCap), Math.max(0, cookingLevel - 1));
        }

        public double passiveCookingSpeed(int cookingLevel) {
            return levelPassiveEnabled ? levelBonusSteps(cookingLevel) * speedPerLevel : 0.0;
        }

        public double passivePerfectChance(int cookingLevel, boolean starsEnabled) {
            return levelPassiveEnabled && starsEnabled ? levelBonusSteps(cookingLevel) * perfectPerLevel : 0.0;
        }

        public List<SkillEntry> visibleEntries(boolean starsEnabled) {
            List<SkillEntry> result = new ArrayList<>();
            for (SkillEntry entry : entries) {
                if (entry.requiresStars() && !starsEnabled) continue;
                if (entry.group() == Group.EXPERIMENTAL && !experimentalEnabled) continue;
                result.add(entry);
            }
            return result;
        }

        public double skillValue(String id, boolean starsEnabled) {
            if (!skillsEnabled) return 0.0;
            for (SkillEntry entry : entries) {
                if (!entry.id().equals(id)) continue;
                if (entry.requiresStars() && !starsEnabled) return 0.0;
                if (entry.group() == Group.EXPERIMENTAL && !experimentalEnabled) return 0.0;
                return entry.totalValue();
            }
            return 0.0;
        }

        public double totalCookingSpeed(int cookingLevel, boolean starsEnabled) {
            return passiveCookingSpeed(cookingLevel) + skillValue(ID_COOKING_SPEED, starsEnabled);
        }

        public double totalPerfectChance(int cookingLevel, boolean starsEnabled) {
            if (!starsEnabled) return 0.0;
            return passivePerfectChance(cookingLevel, true) + skillValue(ID_PERFECT_CHANCE, true);
        }
    }

    private static volatile Snapshot authoritativeSnapshot;
    private static volatile Consumer<String> upgradeHandler;
    private static volatile Consumer<String> downgradeHandler;
    private static volatile Runnable resetHandler;

    private static final Map<String, Deque<Integer>> PREVIEW_VANILLA_PAID = new LinkedHashMap<>();
    private static final Map<String, Deque<Integer>> PREVIEW_VALHEIM_PAID = new LinkedHashMap<>();

    private ClientSkillState() {}

    /** Called by the S2C skills sync packet handler once backend wiring is complete. */
    public static synchronized void accept(Snapshot snapshot) {
        authoritativeSnapshot = snapshot;
    }

    /** Compatibility overload before downgrade (-) C2S packet is bound. */
    public static void setRequestHandlers(Consumer<String> onUpgrade, Runnable onReset) {
        setRequestHandlers(onUpgrade, null, onReset);
    }

    /** Called by backend networking bootstrap to bind upgrade (+), downgrade (-) and reset C2S packets. */
    public static void setRequestHandlers(Consumer<String> onUpgrade, Consumer<String> onDowngrade, Runnable onReset) {
        upgradeHandler = onUpgrade;
        downgradeHandler = onDowngrade;
        resetHandler = onReset;
    }

    public static boolean hasDowngradeHandler() {
        return authoritativeSnapshot == null || downgradeHandler != null;
    }

    /** Called from {@link ClientJournalState#clear()} on disconnect. */
    public static synchronized void clear() {
        authoritativeSnapshot = null;
        PREVIEW_VANILLA_PAID.clear();
        PREVIEW_VALHEIM_PAID.clear();
    }

    /** True whenever either attribute upgrades or cooking-level passives are enabled. */
    public static boolean isPageVisible() {
        Snapshot snap = authoritativeSnapshot;
        return snap == null || snap.skillsEnabled() || snap.levelPassiveEnabled();
    }

    public static Snapshot current() {
        Snapshot snap = authoritativeSnapshot;
        return snap != null ? snap : previewSnapshot();
    }

    public static synchronized void requestUpgrade(String skillId) {
        if (authoritativeSnapshot != null) {
            Consumer<String> handler = upgradeHandler;
            if (handler != null) handler.accept(skillId);
            return;
        }
        Snapshot snap = previewSnapshot();
        int level = ClientJournalState.cookingLevel();
        for (SkillEntry entry : snap.entries()) {
            if (!entry.id().equals(skillId)) continue;
            if (entry.maxed() || level < entry.requiredCookingLevel() || snap.availablePoints() < entry.nextCost()) return;
            Map<String, Deque<Integer>> paid = snap.valheimMode() ? PREVIEW_VALHEIM_PAID : PREVIEW_VANILLA_PAID;
            paid.computeIfAbsent(skillId, k -> new ArrayDeque<>()).addLast(entry.nextCost());
            return;
        }
    }

    public static synchronized void requestDowngrade(String skillId) {
        if (authoritativeSnapshot != null) {
            Consumer<String> handler = downgradeHandler;
            if (handler != null) handler.accept(skillId);
            return;
        }
        Map<String, Deque<Integer>> paid = isValheimMode() ? PREVIEW_VALHEIM_PAID : PREVIEW_VANILLA_PAID;
        Deque<Integer> stack = paid.get(skillId);
        if (stack != null && !stack.isEmpty()) {
            stack.removeLast();
            if (stack.isEmpty()) paid.remove(skillId);
        }
    }

    public static synchronized void requestReset() {
        if (authoritativeSnapshot != null) {
            Runnable handler = resetHandler;
            if (handler != null) handler.run();
            return;
        }
        if (isValheimMode()) PREVIEW_VALHEIM_PAID.clear();
        else PREVIEW_VANILLA_PAID.clear();
    }

    /** Compact numeric string (without heart/nutrition glyph, which UI renders with bitmap fonts). */
    public static String formatPlainValue(double value, ValueFormat format) {
        boolean zero = Math.abs(value) < 1e-6;
        return switch (format) {
            case FLAT -> (zero ? "0" : "+" + compactDecimal(value));
            case SHIELD -> compactDecimal(value);
            case PERCENT -> (zero ? "0%" : "+" + compactDecimal(value * 100.0) + "%");
            case NEGATIVE_PERCENT -> (zero ? "0%" : "-" + compactDecimal(Math.abs(value) * 100.0) + "%");
            case SECONDS -> (zero ? "0s" : "+" + compactDecimal(value) + "s");
            case SLOTS -> (zero ? "0" : "+" + Math.round(value));
            case DUAL_NUTRITION -> (zero ? "0" : "+" + Math.round(value));
        };
    }

    public static String compactDecimal(double value) {
        double rounded = Math.round(value * 10.0) / 10.0;
        if (Math.abs(rounded - Math.rint(rounded)) < 1e-6) {
            return Long.toString(Math.round(rounded));
        }
        return String.format(Locale.ROOT, "%.1f", rounded);
    }

    /** Full tooltip summary lines of active bonuses (used by sidebar hover and top stat strip hover). */
    public static List<Component> activeBonusLines(Snapshot snap, int cookingLevel, boolean starsEnabled) {
        List<Component> lines = new ArrayList<>();
        double health = snap.skillValue(ID_HEALTH, starsEnabled);
        if (health > 1e-6) {
            lines.add(Component.translatable("cuisinejournal.skills.summary.health", compactDecimal(health)));
        }
        if (snap.valheimMode()) {
            int mainSlots = (int) Math.round(snap.skillValue(ID_MAIN_SLOTS, starsEnabled));
            int tempSlots = (int) Math.round(snap.skillValue(ID_TEMP_SLOTS, starsEnabled));
            if (mainSlots > 0 || tempSlots > 0) {
                lines.add(Component.translatable("cuisinejournal.skills.summary.slots", 2 + mainSlots, tempSlots));
            }
        } else {
            int appetite = (int) Math.round(snap.skillValue(ID_APPETITE, starsEnabled));
            if (appetite > 0) {
                lines.add(Component.translatable("cuisinejournal.skills.summary.appetite", appetite));
            }
        }
        double speed = snap.totalCookingSpeed(cookingLevel, starsEnabled);
        if (speed > 1e-6) {
            lines.add(Component.translatable("cuisinejournal.skills.summary.cooking_speed", compactDecimal(speed * 100.0)));
        }
        double perfect = snap.totalPerfectChance(cookingLevel, starsEnabled);
        if (starsEnabled && perfect > 1e-6) {
            lines.add(Component.translatable("cuisinejournal.skills.summary.perfect_chance", compactDecimal(perfect * 100.0)));
        }
        double eating = snap.skillValue(ID_EATING_SPEED, starsEnabled);
        if (eating > 1e-6) {
            lines.add(Component.translatable("cuisinejournal.skills.summary.eating_speed", compactDecimal(eating * 100.0)));
        }
        if (snap.valheimMode() && snap.experimentalEnabled()) {
            double tempSec = snap.skillValue(ID_TEMP_DURATION, starsEnabled);
            if (tempSec > 1e-6) {
                lines.add(Component.translatable("cuisinejournal.skills.summary.temp_duration", compactDecimal(tempSec)));
            }
        } else if (!snap.valheimMode()) {
            double regen = snap.skillValue(ID_SATURATION_REGEN, starsEnabled);
            if (regen > 1e-6) {
                lines.add(Component.translatable("cuisinejournal.skills.summary.saturation_regen", compactDecimal(regen * 100.0)));
            }
        }
        double shield = snap.skillValue(ID_FOOD_SHIELD, starsEnabled);
        if (shield > 1e-6) {
            lines.add(Component.translatable("cuisinejournal.skills.summary.food_shield", compactDecimal(shield)));
        }
        return lines;
    }

    // --------------------------------------------------------- preview model

    private static boolean isValheimMode() {
        var rules = ClientJournalState.rules();
        return rules != null && !rules.vanillaFood();
    }

    private static synchronized Snapshot previewSnapshot() {
        boolean valheim = isValheimMode();
        boolean stars = ClientJournalState.starsEnabled();
        int totalDishes = Math.max(1, ClientJournalState.dishCount());
        int discovered = Math.max(0, ClientJournalState.discoveredCount());
        Map<String, Deque<Integer>> paidMap = valheim ? PREVIEW_VALHEIM_PAID : PREVIEW_VANILLA_PAID;

        List<Spec> specs = defaultSpecs(valheim, totalDishes);
        int sumFirst = 0;
        double sumTail = 0.0;
        for (Spec spec : specs) {
            if (spec.group == Group.EXPERIMENTAL) continue;
            if (spec.requiresStars && !stars) continue;
            sumFirst += spec.firstCost;
            for (int lv = 2; lv <= spec.maxLevel; lv++) sumTail += tailWeight(spec, lv);
        }
        double targetBudget = DEFAULT_BUILD_BUDGET_RATIO * totalDishes;
        double tailBudget = Math.max(sumTail * 0.15, targetBudget - sumFirst);
        double tailScale = sumTail > 0 ? tailBudget / sumTail : 1.0;

        List<SkillEntry> entries = new ArrayList<>(specs.size());
        int spent = 0;
        for (Spec spec : specs) {
            Deque<Integer> stack = paidMap.get(spec.id);
            int level = stack == null ? 0 : Math.min(spec.maxLevel, stack.size());
            if (stack != null) for (int c : stack) spent += c;
            int refund = stack == null || stack.isEmpty() ? 0 : stack.peekLast();
            int nextCost = level >= spec.maxLevel ? 0 : computeCost(spec, level + 1, tailScale);
            entries.add(new SkillEntry(spec.id, spec.group, spec.icon, level, spec.maxLevel,
                    spec.valuePerLevel, spec.format, nextCost, refund, spec.requiredLevel, spec.requiresStars));
        }

        return new Snapshot(true, true, false, valheim, discovered, spent,
                DEFAULT_UPGRADE_XP_CAP, DEFAULT_DOWNGRADE_XP_COST, DEFAULT_RESET_XP_COST,
                DEFAULT_LEVEL_CAP, DEFAULT_SPEED_PER_LEVEL, DEFAULT_PERFECT_PER_LEVEL, entries, false);
    }

    private record Spec(String id, Group group, String icon, int maxLevel, double valuePerLevel,
                        ValueFormat format, int firstCost, double tailFactor, int requiredLevel, boolean requiresStars) {}

    private static List<Spec> defaultSpecs(boolean valheim, int totalDishes) {
        List<Spec> list = new ArrayList<>();
        if (valheim) {
            int healthMax = totalDishes <= 150 ? 5 : totalDishes <= 400 ? 7 : totalDishes <= 800 ? 8 : 10;
            int mainMax = totalDishes <= 80 ? 2 : totalDishes <= 250 ? 3 : 4;
            int tempMax = totalDishes <= 80 ? 1 : 2;
            list.add(new Spec(ID_HEALTH, Group.BODY, "minecraft:golden_apple", healthMax, 2.0, ValueFormat.FLAT, 2, 1.1, 1, false));
            list.add(new Spec(ID_MAIN_SLOTS, Group.BODY, "minecraft:rabbit_stew", mainMax, 1.0, ValueFormat.SLOTS, 3, 2.2, 1, false));
            list.add(new Spec(ID_TEMP_SLOTS, Group.BODY, "minecraft:sweet_berries", tempMax, 1.0, ValueFormat.SLOTS, 4, 4.0, 1, false));
        } else {
            // Vanilla: small packs cap at +10 hearts (+20 HP), large packs scale up to +20 hearts (+40 HP).
            int healthMax = totalDishes <= 120 ? 10 : totalDishes <= 300 ? 14 : totalDishes <= 600 ? 17 : 20;
            int appetiteMax = totalDishes <= 80 ? 3 : totalDishes <= 250 ? 4 : 5;
            list.add(new Spec(ID_HEALTH, Group.BODY, "minecraft:golden_apple", healthMax, 2.0, ValueFormat.FLAT, 1, 0.7, 1, false));
            list.add(new Spec(ID_APPETITE, Group.BODY, "minecraft:cooked_beef", appetiteMax, 4.0, ValueFormat.DUAL_NUTRITION, 2, 1.5, 1, false));
        }
        int speedMax = totalDishes <= 80 ? 4 : totalDishes <= 300 ? 5 : 6;
        int perfectMax = totalDishes <= 80 ? 4 : totalDishes <= 300 ? 5 : 6;
        int eatMax = totalDishes <= 80 ? 4 : 5;
        list.add(new Spec(ID_COOKING_SPEED, Group.CULINARY, "minecraft:blaze_powder", speedMax, 0.15, ValueFormat.PERCENT, 2, 1.1, 1, false));
        list.add(new Spec(ID_PERFECT_CHANCE, Group.CULINARY, "minecraft:golden_carrot", perfectMax, 0.015, ValueFormat.PERCENT, 2, 1.3, 1, true));
        list.add(new Spec(ID_EATING_SPEED, Group.CULINARY, "minecraft:cookie", eatMax, 0.05, ValueFormat.NEGATIVE_PERCENT, 1, 1.0, 1, false));
        if (valheim) {
            int tempDurMax = totalDishes <= 80 ? 3 : 4;
            list.add(new Spec(ID_TEMP_DURATION, Group.EXPERIMENTAL, "minecraft:clock", tempDurMax, 2.5, ValueFormat.SECONDS, 2, 1.1, 1, false));
        } else {
            int regenMax = totalDishes <= 80 ? 3 : 4;
            list.add(new Spec(ID_SATURATION_REGEN, Group.CULINARY, "minecraft:glistering_melon_slice", regenMax, 0.10, ValueFormat.PERCENT, 2, 1.1, 1, false));
        }
        list.add(new Spec(ID_FOOD_SHIELD, Group.EXPERIMENTAL, "minecraft:shield", 1, 4.0, ValueFormat.SHIELD, 10, 0.0, 20, false));
        return list;
    }

    private static double tailWeight(Spec spec, int lv) {
        int step = lv - 1;
        return spec.tailFactor * step * step;
    }

    /** Level 1 stays accessible (1..4 pts); higher levels steepen smoothly to hit the ~1.55*N build budget. */
    private static int computeCost(Spec spec, int lv, double tailScale) {
        if (lv <= 1) return Math.max(1, spec.firstCost);
        int prev = computeCost(spec, lv - 1, tailScale);
        int raw = (int) Math.round(spec.firstCost + tailWeight(spec, lv) * tailScale);
        return Math.max(prev + 1, raw);
    }
}
