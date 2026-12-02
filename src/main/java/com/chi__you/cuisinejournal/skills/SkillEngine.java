package com.chi__you.cuisinejournal.skills;

import com.chi__you.cuisinejournal.Constants;
import com.chi__you.cuisinejournal.config.ConfigEnums.DiscoveryMode;
import com.chi__you.cuisinejournal.config.ServerConfig;
import com.chi__you.cuisinejournal.config.ServerConfig.SkillOverride;
import com.chi__you.cuisinejournal.culinary.CulinaryProfile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/** Server rules shared by purchase validation, skill-page quotes and gameplay effects. */
public final class SkillEngine {
    private SkillEngine() {}

    public enum Group { BODY, CULINARY, EXPERIMENTAL }
    public enum ValueFormat { FLAT, PERCENT, NEGATIVE_PERCENT, SECONDS, SLOTS, DUAL_NUTRITION, SHIELD }
    public record Entry(String id, Group group, String iconItemId, int level, int maxLevel,
                        double valuePerLevel, ValueFormat format, int nextCost, int refundPoints,
                        int requiredCookingLevel, boolean requiresStars) {}

    private enum Skill {
        VANILLA_HEALTH("health", Group.BODY, "golden_apple", ValueFormat.FLAT, 2, 1, .7,
                n -> n <= 120 ? 10 : n <= 300 ? 14 : n <= 600 ? 17 : 20),
        VALHEIM_HEALTH("health", Group.BODY, "golden_apple", ValueFormat.FLAT, 2, 2, 1.1,
                n -> n <= 150 ? 5 : n <= 400 ? 7 : n <= 800 ? 8 : 10),
        APPETITE("appetite", Group.BODY, "cooked_beef", ValueFormat.DUAL_NUTRITION, 4, 2, 1.5,
                n -> n <= 80 ? 3 : n <= 250 ? 4 : 5),
        MAIN_SLOTS("main_slots", Group.BODY, "rabbit_stew", ValueFormat.SLOTS, 1, 3, 2.2,
                n -> n <= 80 ? 2 : n <= 250 ? 3 : 4),
        TEMP_SLOTS("temp_slots", Group.BODY, "sweet_berries", ValueFormat.SLOTS, 1, 4, 4.0,
                n -> n <= 80 ? 1 : 2),
        COOKING_SPEED("cooking_speed", Group.CULINARY, "blaze_powder", ValueFormat.PERCENT, .15, 2, 1.1,
                n -> n <= 80 ? 4 : n <= 300 ? 5 : 6),
        PERFECT_CHANCE("perfect_chance", Group.CULINARY, "golden_carrot", ValueFormat.PERCENT, .015, 2, 1.3,
                n -> n <= 80 ? 4 : n <= 300 ? 5 : 6),
        EATING_SPEED("eating_speed", Group.CULINARY, "cookie", ValueFormat.NEGATIVE_PERCENT, .05, 1, 1.0,
                n -> n <= 80 ? 4 : 5),
        SATURATION_REGEN("saturation_regen", Group.CULINARY, "glistering_melon_slice", ValueFormat.PERCENT, .10, 2, 1.1,
                n -> n <= 80 ? 3 : 4),
        TEMP_DURATION("temp_duration", Group.EXPERIMENTAL, "clock", ValueFormat.SECONDS, 2.5, 2, 1.1,
                n -> n <= 80 ? 3 : 4),
        FOOD_SHIELD("food_shield", Group.EXPERIMENTAL, "shield", ValueFormat.SHIELD, 4, 10, 0, n -> 1);

        final String id, iconItemId, vanillaKey, valheimKey;
        final Group group;
        final ValueFormat format;
        final double value, tailFactor;
        final int firstCost;
        final IntUnaryOperator catalogueCap;

        Skill(String id, Group group, String icon, ValueFormat format, double value,
              int firstCost, double tailFactor, IntUnaryOperator catalogueCap) {
            this.id = id;
            this.group = group;
            this.iconItemId = "minecraft:" + icon;
            this.format = format;
            this.value = value;
            this.firstCost = firstCost;
            this.tailFactor = tailFactor;
            this.catalogueCap = catalogueCap;
            this.vanillaKey = "vanilla:" + id;
            this.valheimKey = "valheim:" + id;
        }

        boolean visible(ServerConfig config, SkillOverride mode, SkillOverride common) {
            return (this != PERFECT_CHANCE || config.mastery.enabled)
                    && (group != Group.EXPERIMENTAL || config.skills.experimentalFeatures)
                    && !Boolean.FALSE.equals(first(mode.enabled, common.enabled));
        }

        int cap(int dishCount, SkillOverride mode, SkillOverride common) {
            Integer override = first(mode.maxLevel, common.maxLevel);
            return override == null ? catalogueCap.applyAsInt(dishCount) : Math.max(0, override);
        }

        double valuePerLevel(SkillOverride mode, SkillOverride common) {
            Double override = first(mode.valuePerLevel, common.valuePerLevel);
            return override == null ? value : override;
        }

        int requiredLevel(SkillOverride mode, SkillOverride common) {
            Integer override = first(mode.requiredCookingLevel, common.requiredCookingLevel);
            return override == null ? (this == FOOD_SHIELD ? 20 : 1) : Math.max(1, override);
        }

        double floorSum(int cap, List<Integer> costs) {
            if (cap <= 0 || costs != null) return 0;
            return (double) firstCost * cap;
        }

        double tailWeight(int level) {
            if (level <= 1) return 0;
            int step = level - 1;
            return tailFactor * step * step;
        }

        double tailSum(int cap, List<Integer> costs) {
            if (cap <= 0) return 0;
            if (costs != null) {
                int explicit = Math.min(cap, costs.size());
                double sum = 0;
                for (int i = 0; i < explicit; i++) sum += costs.get(i);
                return sum + (double) (cap - explicit) * costs.get(explicit - 1);
            }
            double sum = 0;
            for (int lv = 2; lv <= cap; lv++) sum += tailWeight(lv);
            return sum;
        }

        int price(int level, Pricing pricing, SkillOverride mode, SkillOverride common) {
            List<Integer> costs = baseCosts(mode, common);
            Double overrideMult = first(mode.costMultiplier, common.costMultiplier);
            double mult = pricing.globalMultiplier * (overrideMult == null ? 1.0 : overrideMult);
            if (costs != null) {
                double base = costs.get(Math.min(level, costs.size()) - 1);
                double scaled = pricing.autoScale ? base * pricing.tailScale : base;
                long rounded = Math.round(scaled * mult);
                return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, rounded));
            }
            int prev = 0;
            for (int lv = 1; lv <= level; lv++) {
                double raw = lv == 1 ? firstCost
                        : firstCost + tailWeight(lv) * (pricing.autoScale ? pricing.tailScale : 1.0);
                long rounded = Math.round(raw * mult);
                int candidate = (int) Math.max(1L, Math.min(Integer.MAX_VALUE, rounded));
                prev = lv == 1 ? candidate : Math.max(prev, candidate);
            }
            return prev;
        }
    }

    private record Pricing(boolean autoScale, double tailScale, double globalMultiplier) {}

    private static final Map<String, Skill> VANILLA = catalogue(Skill.VANILLA_HEALTH, Skill.APPETITE,
            Skill.COOKING_SPEED, Skill.PERFECT_CHANCE, Skill.EATING_SPEED, Skill.SATURATION_REGEN, Skill.FOOD_SHIELD);
    private static final Map<String, Skill> VALHEIM = catalogue(Skill.VALHEIM_HEALTH, Skill.MAIN_SLOTS, Skill.TEMP_SLOTS,
            Skill.COOKING_SPEED, Skill.PERFECT_CHANCE, Skill.EATING_SPEED, Skill.TEMP_DURATION, Skill.FOOD_SHIELD);
    private static final SkillOverride INHERIT = new SkillOverride();

    private static Map<String, Skill> catalogue(Skill... ordered) {
        Map<String, Skill> skills = new LinkedHashMap<>();
        for (Skill skill : ordered) skills.put(skill.id, skill);
        return skills;
    }

    private static <T> T first(T mode, T common) { return mode != null ? mode : common; }

    private static SkillOverride override(ServerConfig config, String key) {
        Map<String, SkillOverride> overrides = config.skills.overrides;
        if (overrides == null || overrides.isEmpty()) return INHERIT;
        SkillOverride result = overrides.get(key);
        return result == null ? INHERIT : result;
    }

    private static List<Integer> baseCosts(SkillOverride mode, SkillOverride common) {
        if (mode.baseCosts != null && !mode.baseCosts.isEmpty()) return mode.baseCosts;
        return common.baseCosts == null || common.baseCosts.isEmpty() ? null : common.baseCosts;
    }

    private static Pricing pricing(ServerConfig config, boolean valheim, int dishCount) {
        var settings = config.skills;
        if (!settings.autoScaleCosts) return new Pricing(false, 1.0, settings.costMultiplier);
        double floorSum = 0;
        double tailSum = 0;
        for (Skill skill : (valheim ? VALHEIM : VANILLA).values()) {
            if (skill.group == Group.EXPERIMENTAL) continue;
            SkillOverride common = override(config, skill.id);
            SkillOverride mode = override(config, valheim ? skill.valheimKey : skill.vanillaKey);
            if (skill.visible(config, mode, common)) {
                int cap = skill.cap(dishCount, mode, common);
                List<Integer> costs = baseCosts(mode, common);
                floorSum += skill.floorSum(cap, costs);
                tailSum += skill.tailSum(cap, costs);
            }
        }
        double target = settings.buildBudgetRatio * Math.max(1, dishCount);
        double tailScale = tailSum > 0 ? Math.max(0.0, target - floorSum) / tailSum : 1.0;
        return new Pricing(true, tailScale, settings.costMultiplier);
    }

    public static int totalPoints(CulinaryProfile profile, ServerConfig config) {
        return config.discovery.mode == DiscoveryMode.ALWAYS_VISIBLE
                ? profile.preparedOrEatenCount() : profile.discoveredCount();
    }

    public static int upgradeXpCost(ServerConfig config, int pointCost) {
        return 0;
    }

    /** Quotes and effects use the effective level. A lower cap never changes the persisted ledger. */
    public static List<Entry> entries(CulinaryProfile profile, ServerConfig config, boolean valheim, int dishCount) {
        if (!config.skills.enabled) return List.of();
        var catalogue = valheim ? VALHEIM : VANILLA;
        List<Entry> entries = new ArrayList<>(catalogue.size());
        Pricing pricing = pricing(config, valheim, dishCount);
        for (Skill skill : catalogue.values()) {
            SkillOverride common = override(config, skill.id);
            SkillOverride mode = override(config, valheim ? skill.valheimKey : skill.vanillaKey);
            if (!skill.visible(config, mode, common)) continue;
            int maxLevel = skill.cap(dishCount, mode, common);
            int rawLevel = profile.skillLevel(valheim, skill.id);
            int level = Math.min(rawLevel, maxLevel);
            int nextCost = level >= maxLevel ? 0 : skill.price(level + 1, pricing, mode, common);
            int refund = 0;
            if (rawLevel > 0) {
                int lastPaid = profile.lastSkillPayment(valheim, skill.id);
                refund = lastPaid > 0
                        ? Math.min(profile.skillSpent(valheim), lastPaid)
                        : Math.min(profile.skillSpent(valheim), skill.price(rawLevel, pricing, mode, common));
            }
            entries.add(new Entry(skill.id, skill.group, skill.iconItemId, level, maxLevel,
                    skill.valuePerLevel(mode, common), skill.format, nextCost, refund,
                    skill.requiredLevel(mode, common), skill == Skill.PERFECT_CHANCE));
        }
        return entries;
    }

    /** Hot gameplay path: evaluate only the requested skill, without quoting prices or counting discoveries. */
    public static double bonus(CulinaryProfile profile, ServerConfig config, boolean valheim, int dishCount, String id) {
        if (!config.skills.enabled) return 0;
        int level = profile.skillLevel(valheim, id);
        if (level == 0) return 0;
        Skill skill = (valheim ? VALHEIM : VANILLA).get(id);
        if (skill == null) return 0;
        SkillOverride common = override(config, id);
        SkillOverride mode = override(config, valheim ? skill.valheimKey : skill.vanillaKey);
        return skill.visible(config, mode, common)
                ? Math.min(level, skill.cap(dishCount, mode, common)) * skill.valuePerLevel(mode, common) : 0;
    }

    /** -1 rejects without mutation. Otherwise the caller must debit the returned vanilla XP levels. */
    public static int upgrade(CulinaryProfile profile, ServerConfig config, boolean valheim, int dishCount,
                              String id, int experienceLevels, boolean creative) {
        if (!config.skills.enabled || dishCount <= 0 || profile.schemaVersion() > Constants.PROFILE_SCHEMA_VERSION) return -1;
        Skill skill = (valheim ? VALHEIM : VANILLA).get(id);
        if (skill == null) return -1;
        SkillOverride common = override(config, id);
        SkillOverride mode = override(config, valheim ? skill.valheimKey : skill.vanillaKey);
        if (!skill.visible(config, mode, common)) return -1;
        int level = profile.skillLevel(valheim, id);
        if (level >= skill.cap(dishCount, mode, common)) return -1;
        int requiredLevel = skill.requiredLevel(mode, common);
        if (requiredLevel > 1 && profile.cookingLevel(config.progression.toCurve()) < requiredLevel) return -1;
        int price = skill.price(level + 1, pricing(config, valheim, dishCount), mode, common);
        if (price > totalPoints(profile, config) - profile.skillSpent(valheim)) return -1;
        int xpCost = creative ? 0 : upgradeXpCost(config, price);
        if (!creative && experienceLevels < xpCost) return -1;
        profile.recordSkillPurchase(valheim, id, price);
        return xpCost;
    }

    /** -1 rejects without mutation. Otherwise removes 1 level, refunds exact points, and returns XP levels to debit. */
    public static int downgrade(CulinaryProfile profile, ServerConfig config, boolean valheim, int dishCount,
                                String id, int experienceLevels, boolean creative) {
        if (!config.skills.enabled || profile.schemaVersion() > Constants.PROFILE_SCHEMA_VERSION) return -1;
        Skill skill = (valheim ? VALHEIM : VANILLA).get(id);
        if (skill == null) return -1;
        SkillOverride common = override(config, id);
        SkillOverride mode = override(config, valheim ? skill.valheimKey : skill.vanillaKey);
        if (!skill.visible(config, mode, common)) return -1;
        int rawLevel = profile.skillLevel(valheim, id);
        if (rawLevel <= 0) return -1;
        int xpCost = creative ? 0 : Math.max(0, config.skills.downgradeXpCost);
        if (!creative && experienceLevels < xpCost) return -1;
        int fallbackRefund = skill.price(rawLevel, pricing(config, valheim, Math.max(1, dishCount)), mode, common);
        profile.recordSkillDowngrade(valheim, id, fallbackRefund);
        return xpCost;
    }

    /** -1 rejects without mutation. Otherwise the caller must debit the returned vanilla XP levels. */
    public static int reset(CulinaryProfile profile, ServerConfig config, boolean valheim, int experienceLevels, boolean creative) {
        if (!config.skills.enabled || profile.schemaVersion() > Constants.PROFILE_SCHEMA_VERSION || profile.skillSpent(valheim) <= 0) return -1;
        int cost = creative ? 0 : Math.max(0, config.skills.resetExperienceLevels);
        if (!creative && experienceLevels < cost) return -1;
        profile.clearSkillPurchases(valheim);
        return cost;
    }

    private static int passiveSteps(int cookingLevel, ServerConfig config) {
        return cookingLevel <= 1 ? 0 : Math.min(cookingLevel - 1, Math.max(0, config.skills.levelPassiveCap));
    }

    public static double passiveSpeed(int cookingLevel, ServerConfig config) {
        return config.skills.levelPassiveEnabled ? passiveSteps(cookingLevel, config) * config.skills.speedPerLevel : 0;
    }

    public static double passivePerfect(int cookingLevel, ServerConfig config) {
        return config.skills.levelPassiveEnabled && config.mastery.enabled
                ? passiveSteps(cookingLevel, config) * config.skills.perfectPerLevel : 0;
    }
}
