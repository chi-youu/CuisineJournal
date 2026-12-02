package com.chi__you.cuisinejournal.skills;

import com.chi__you.cuisinejournal.Constants;
import com.chi__you.cuisinejournal.config.ConfigEnums.DiscoveryMode;
import com.chi__you.cuisinejournal.config.ServerConfig;
import com.chi__you.cuisinejournal.culinary.CulinaryProfile;
import com.chi__you.cuisinejournal.data.ProfileStorage;
import com.chi__you.cuisinejournal.progression.DiscoveryService;
import com.chi__you.cuisinejournal.recipe.CulinaryAudit;
import com.chi__you.cuisinejournal.recipe.CulinaryRegistries;
import com.chi__you.cuisinejournal.recipe.CulinaryRegistry;
import com.chi__you.cuisinejournal.recipe.FoodCategory;
import com.chi__you.cuisinejournal.recipe.MealEntry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class SkillEngineTest {
    private static final boolean[] MODES = {false, true};
    private static int checks;

    public static void main(String[] args) throws Exception {
        var previous = CulinaryRegistries.current();
        try {
            CulinaryRegistries.publish(catalogue(60));
            discoveryPoints();
            portionPoints();
            dynamicCaps();
            budgets();
            overrides();
            configRoundTrip();
            packetRoundTrip();
            purchasesAndReset();
            passives();
            diskRoundTrip();
        } finally {
            CulinaryRegistries.publish(previous);
        }
        System.out.println("SkillEngineTest: " + checks + " checks passed");
    }

    private static void packetRoundTrip() {
        var config = new ServerConfig();
        config.skills.experimentalFeatures = true;
        for (boolean valheim : MODES) {
            var profile = discovered(60);
            profile.recordSkillPurchase(valheim, "health", 3);
            var state = new SkillPackets.SyncState(true, false, true, valheim, 60, 3, 10, 5, 1,
                    42, .03, .002, SkillEngine.entries(profile, config, valheim, 600),
                    .45, .08, .15, 2.5F, 4, 2, 28, 26);
            var requests = List.of(new SkillPackets.Upgrade("health"), new SkillPackets.Downgrade("health"), new SkillPackets.Reset());
            var packets = new java.util.ArrayList<com.chi__you.cuisinejournal.network.CuisineJournalPacket>(requests);
            packets.add(state);
            for (var packet : packets) {
                var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    packet.write(buffer);
                    var decoded = com.chi__you.cuisinejournal.network.Network.decode(packet.id(), buffer);
                    check(packet.equals(decoded) && !buffer.isReadable(), "skill requests and full snapshots retain every wire field");
                    boolean toServer = packet instanceof SkillPackets.Upgrade
                            || packet instanceof SkillPackets.Downgrade
                            || packet instanceof SkillPackets.Reset;
                    check(com.chi__you.cuisinejournal.network.PacketSafety.allowed(packet.id(), toServer)
                            && !com.chi__you.cuisinejournal.network.PacketSafety.allowed(packet.id(), !toServer),
                            "skill snapshots cannot arrive as purchases and requests cannot arrive as state");
                } finally {
                    buffer.release();
                }
            }
        }
    }


    private static void configRoundTrip() {
        var config = new ServerConfig();
        var override = new ServerConfig.SkillOverride();
        override.maxLevel = 3;
        override.baseCosts = List.of(2, 5);
        override.valuePerLevel = 3.5;
        config.skills.overrides.put("vanilla:health", override);
        String saved = com.chi__you.cuisinejournal.config.Toml.write(config, List.of());
        var restored = com.chi__you.cuisinejournal.config.Toml.read(saved, ServerConfig.class);
        restored.validate();
        var vanilla = entry(discovered(0), restored, false, 600, "health");
        var other = entry(discovered(0), restored, true, 600, "health");
        check(vanilla.maxLevel() == 3 && vanilla.valuePerLevel() == 3.5 && other.valuePerLevel() == 2
                && restored.skills.overrides.get("vanilla:health").baseCosts.equals(List.of(2, 5)),
                "saving server settings retains scoped costs and effects without changing the other mode");
    }

    private static void discoveryPoints() {
        var c = new ServerConfig();
        var p = discovered(0);
        check(c.discovery.mode == DiscoveryMode.COOK_OR_EAT, "new worlds count cooking and eating");
        check(DiscoveryService.accepts(c.discovery, DiscoveryService.Trigger.PREPARED)
                && DiscoveryService.mark(p, id(0), 1) && SkillEngine.totalPoints(p, c) == 1, "cook discovers one new dish");
        check(DiscoveryService.accepts(c.discovery, DiscoveryService.Trigger.EATEN)
                && DiscoveryService.mark(p, id(1), 2) && SkillEngine.totalPoints(p, c) == 2, "eat discovers one different dish");
        check(!DiscoveryService.mark(p, id(0), 3) && !DiscoveryService.mark(p, id(1), 3)
                && SkillEngine.totalPoints(p, c) == 2, "repeats cannot mint points");

        c.discovery.mode = DiscoveryMode.ALWAYS_VISIBLE;
        for (ResourceLocation dish : CulinaryRegistries.current().targets()) p.meal(dish).discover(1);
        check(p.discoveredCount() == 60 && SkillEngine.totalPoints(p, c) == 0, "merely revealing the whole catalogue pays nothing");
        p.meal(id(0)).recordPreparation(4, 12, null);
        p.meal(id(0)).recordEaten(5, 2);
        p.meal(id(1)).recordEaten(5, 1);
        p.meal(id(2)).recordServed(1);
        p.meal(id(99)).recordPreparation(5, 3, null);
        check(SkillEngine.totalPoints(p, c) == 2, "count distinct tried catalogue dishes, not portions, serving credits or removed entries");
    }

    private static void portionPoints() throws ReflectiveOperationException {
        var previous = CulinaryRegistries.current();
        var registry = catalogue(3);
        var whole = id(0);
        var slice = id(1);
        var otherSlice = id(2);
        var origins = CulinaryRegistry.class.getDeclaredField("portionOrigins");
        origins.setAccessible(true);
        origins.set(registry, Map.of(slice, whole, otherSlice, whole));
        try {
            CulinaryRegistries.publish(registry);
            var c = new ServerConfig();
            c.discovery.mode = DiscoveryMode.ALWAYS_VISIBLE;
            var p = discovered(3);
            check(SkillEngine.totalPoints(p, c) == 0, "revealing the whole dish and both slices earns no points");
            p.meal(whole).recordPreparation(1, 4, null);
            check(p.preparationRecord(slice) == p.peekMeal(whole) && p.preparationRecord(otherSlice) == p.peekMeal(whole)
                    && SkillEngine.totalPoints(p, c) == 1, "shared preparation history does not mint points for uneaten slices");
            p.meal(slice).recordEaten(2, 1);
            check(SkillEngine.totalPoints(p, c) == 2, "personally eating a distinct slice adds exactly its own point");
            p.meal(whole).recordPreparation(3, 1, null);
            p.meal(slice).recordEaten(3, 6);
            check(SkillEngine.totalPoints(p, c) == 2, "repeats cannot claim the untouched sibling slice");
            c.discovery.mode = DiscoveryMode.COOK_OR_EAT;
            check(SkillEngine.totalPoints(p, c) == p.discoveredCount() && p.discoveredCount() == 3,
                    "normal discovery still uses catalogue discovery rather than personally tried records");
        } finally {
            CulinaryRegistries.publish(previous);
        }
    }

    private static void dynamicCaps() {
        var c = new ServerConfig();
        var p = discovered(0);
        for (int[] boundary : new int[][]{{1, 10}, {120, 10}, {121, 14}, {300, 14}, {301, 17}, {600, 17}, {601, 20}}) {
            var health = entry(p, c, false, boundary[0], "health");
            check(health.maxLevel() == boundary[1], "Vanilla HP cap at " + boundary[0]);
            close(2.0 * boundary[1], health.maxLevel() * health.valuePerLevel(), "Vanilla HP gain");
        }
        for (int[] boundary : new int[][]{{1, 5}, {150, 5}, {151, 7}, {400, 7}, {401, 8}, {800, 8}, {801, 10}}) {
            var health = entry(p, c, true, boundary[0], "health");
            check(health.maxLevel() == boundary[1], "Valheim HP cap at " + boundary[0]);
            close(2.0 * boundary[1], health.maxLevel() * health.valuePerLevel(), "Valheim HP gain");
        }
        check(entry(p, c, false, 80, "appetite").maxLevel() == 3 && entry(p, c, false, 250, "appetite").maxLevel() == 4
                && entry(p, c, false, 251, "appetite").maxLevel() == 5, "Vanilla appetite catalogue tiers");
        check(entry(p, c, true, 80, "main_slots").maxLevel() == 2 && entry(p, c, true, 250, "main_slots").maxLevel() == 3
                && entry(p, c, true, 251, "main_slots").maxLevel() == 4, "Valheim main slot catalogue tiers");
        check(entry(p, c, true, 80, "temp_slots").maxLevel() == 1 && entry(p, c, true, 81, "temp_slots").maxLevel() == 2,
                "Valheim temporary slot catalogue tiers");
        check(entry(p, c, false, 80, "saturation_regen").maxLevel() == 3 && entry(p, c, false, 81, "saturation_regen").maxLevel() == 4,
                "Vanilla saturation regen catalogue tiers");
        check(!visible(p, c, true, 80, "temp_duration"), "Valheim temporary food duration is hidden unless experimental features are enabled");
        c.skills.experimentalFeatures = true;
        check(entry(p, c, true, 80, "temp_duration").maxLevel() == 3 && entry(p, c, true, 81, "temp_duration").maxLevel() == 4,
                "Valheim experimental temporary food duration catalogue tiers");
        c.skills.experimentalFeatures = false;
        for (boolean valheim : MODES) {
            check(entry(p, c, valheim, 80, "eating_speed").maxLevel() == 4 && entry(p, c, valheim, 81, "eating_speed").maxLevel() == 5,
                    "eating speed catalogue tiers");
            for (String skill : List.of("cooking_speed", "perfect_chance")) {
                check(entry(p, c, valheim, 80, skill).maxLevel() == 4 && entry(p, c, valheim, 81, skill).maxLevel() == 5
                        && entry(p, c, valheim, 300, skill).maxLevel() == 5 && entry(p, c, valheim, 301, skill).maxLevel() == 6,
                        "catalogue tiers for " + skill);
            }
        }
        var built = discovered(60);
        c.skills.autoScaleCosts = false;
        c.skills.costMultiplier = 0.1;
        for (int level = 1; level <= 11; level++) {
            check(SkillEngine.upgrade(built, c, false, 601, "health", 0, true) == 0, "large-pack health level " + level);
        }
        int paid = built.skillSpent(false);
        check(SkillEngine.bonus(built, c, false, 120, "health") == 20 && entry(built, c, false, 120, "health").nextCost() == 0
                && SkillEngine.upgrade(built, c, false, 120, "health", 0, true) == -1 && built.skillLevel(false, "health") == 11 && built.skillSpent(false) == paid,
                "catalogue shrinking below a bought level caps only its effective bonus");
        check(SkillEngine.bonus(built, c, false, 601, "health") == 22, "catalogue expansion reactivates previously bought levels");
    }

    private static void budgets() {
        var c = new ServerConfig();
        for (boolean valheim : MODES) for (boolean stars : MODES) {
            c.mastery.enabled = stars;
            for (int n : new int[]{1, 8, 60, 120, 250, 400, 600, 801, 1000}) {
                var p = discovered(0);
                c.skills.experimentalFeatures = false;
                var entries = SkillEngine.entries(p, c, valheim, n);
                c.skills.experimentalFeatures = true;
                var withExperiments = SkillEngine.entries(p, c, valheim, n);
                int expectedExperimental = valheim ? 2 : 1;
                check(withExperiments.size() == entries.size() + expectedExperimental
                                && withExperiments.subList(0, entries.size()).equals(entries),
                        "experimental skills never compete for the ordinary price denominator");
                int prices = 0, numLevels = 0;
                for (var skill : entries) {
                    int lv1 = entry(p, c, valheim, n, skill.id()).nextCost();
                    check(lv1 >= 1 && lv1 <= 4, "first level stays early-friendly even in large packs: " + skill.id() + " N=" + n + " lv1=" + lv1);
                    for (int lv = 1; lv <= skill.maxLevel(); lv++) {
                        int price = entry(p, c, valheim, n, skill.id()).nextCost();
                        check(price >= 1, "each level costs at least one point");
                        prices += price;
                        numLevels++;
                        p.recordSkillPurchase(valheim, skill.id(), price);
                    }
                    check(entry(p, c, valheim, n, skill.id()).nextCost() == 0, "capped skills offer no further purchase");
                }
                check(prices > n, "fully exploring cannot buy every ordinary skill: N=" + n);
                // Below this scale the early-friendly Lv.1 floor dominates; at larger scales total build stays near 155% of N.
                if (n >= 60) check(Math.abs(prices - 1.55 * n) <= .5 * numLevels + 1,
                        "default full build is near 155% of the catalogue, not the visible experimental pool: N=" + n + " prices=" + prices);
            }
        }
    }

    private static void overrides() {
        var c = new ServerConfig();
        c.skills.autoScaleCosts = false;
        c.skills.costMultiplier = 2;
        var common = new ServerConfig.SkillOverride();
        common.maxLevel = 3;
        common.valuePerLevel = 3.0;
        common.baseCosts = List.of(2, 5);
        common.costMultiplier = 1.5;
        common.requiredCookingLevel = 2;
        c.skills.overrides.put("health", common);
        var scoped = new ServerConfig.SkillOverride();
        scoped.valuePerLevel = 7.0;
        c.skills.overrides.put("vanilla:health", scoped);
        var p = discovered(60);
        int n = 60;
        var vanilla = entry(p, c, false, n, "health");
        var valheim = entry(p, c, true, n, "health");
        check(vanilla.maxLevel() == 3 && valheim.maxLevel() == 3 && vanilla.valuePerLevel() == 7.0 && valheim.valuePerLevel() == 3.0,
                "scoped fields take precedence without replacing the generic override");
        check(vanilla.nextCost() == 6 && valheim.nextCost() == 6 && vanilla.requiredCookingLevel() == 2,
                "global and per-skill multipliers apply to explicit prices even without automatic scaling");
        check(SkillEngine.upgrade(p, c, false, n, "health", 10, false) == -1, "custom cooking level gate");
        p.setCookingXp(c.progression.toCurve().totalXpForLevel(2));
        for (int price : new int[]{6, 15, 15}) {
            int before = p.skillSpent(false);
            check(entry(p, c, false, n, "health").nextCost() == price
                    && SkillEngine.upgrade(p, c, false, n, "health", 0, false) == 0
                    && p.skillSpent(false) == before + price, "charge the quote with default 0 upgrade XP, repeating the last explicit base price");
        }
        check(SkillEngine.upgrade(p, c, false, n, "health", 10, false) == -1 && p.skillLevel(false, "health") == 3, "capped purchases rejected");
        scoped.maxLevel = 1;
        scoped.costMultiplier = 4.0;
        check(SkillEngine.bonus(p, c, false, n, "health") == 7 && entry(p, c, false, n, "health").level() == 1
                && p.skillLevel(false, "health") == 3 && p.skillSpent(false) == 36, "smaller cap changes only effective levels, never historical prices");
        scoped.maxLevel = null;
        common.enabled = false;
        check(!visible(p, c, false, n, "health") && SkillEngine.bonus(p, c, false, n, "health") == 0, "disabled override hides and suspends existing purchases");
        scoped.enabled = true;
        check(SkillEngine.bonus(p, c, false, n, "health") == 21 && !visible(p, c, true, n, "health"),
                "scoped re-enable restores all purchased levels in only that mode");

        for (String other : List.of("appetite", "cooking_speed", "perfect_chance", "eating_speed", "saturation_regen")) {
            var disabled = new ServerConfig.SkillOverride();
            disabled.enabled = false;
            c.skills.overrides.put(other, disabled);
        }
        c.skills.autoScaleCosts = true;
        c.skills.buildBudgetRatio = 1.8;
        scoped.costMultiplier = null;
        p.clearSkillPurchases(false);
        // Only health participates: base sum = 2 + 5 + 5 = 12; scale = 1.8 * 60 / 12 * 2 = 18.
        check(entry(p, c, false, n, "health").nextCost() == 54 && SkillEngine.upgrade(p, c, false, n, "health", 0, false) == 0,
                "automatic budget uses overridden caps and explicit base arrays, excluding disabled skills");
        check(entry(p, c, false, n, "health").nextCost() == 135 && SkillEngine.upgrade(p, c, false, n, "health", 10, false) == -1
                && p.skillSpent(false) == 54, "effective quote retains the multipliers without repricing previous levels");
    }

    private static void purchasesAndReset() throws Exception {
        var c = new ServerConfig();
        c.skills.autoScaleCosts = false;
        var empty = discovered(0);
        check(SkillEngine.upgrade(empty, c, false, 60, "health", 10, false) == -1 && empty.skillSpent(false) == 0 && !empty.isDirty(),
                "insufficient points cause no write");
        check(SkillEngine.downgrade(empty, c, false, 60, "health", 10, false) == -1 && !empty.isDirty(),
                "downgrade at level 0 causes no write");
        check(SkillEngine.reset(empty, c, false, 100, true) == -1, "no reset without spending, even in creative");
        var p = discovered(60);
        check(SkillEngine.upgrade(p, c, false, 60, "unknown", 10, false) == -1
                && SkillEngine.upgrade(p, c, true, 60, "appetite", 10, false) == -1
                && SkillEngine.upgrade(p, c, false, 60, "main_slots", 10, false) == -1, "unknown and wrong-mode skills rejected");
        check(SkillEngine.upgrade(p, c, false, 60, "food_shield", 10, false) == -1 && !visible(p, c, false, 60, "food_shield")
                && SkillEngine.upgrade(p, c, true, 60, "temp_duration", 10, false) == -1 && !visible(p, c, true, 60, "temp_duration"),
                "experimental switch is enforced server-side");
        c.skills.experimentalFeatures = true;
        check(SkillEngine.upgrade(p, c, true, 60, "temp_duration", 0, false) == 0
                && SkillEngine.bonus(p, c, true, 60, "temp_duration") == 2.5,
                "experimental switch unlocks Valheim temporary food duration");
        c.skills.experimentalFeatures = false;
        check(SkillEngine.bonus(p, c, true, 60, "temp_duration") == 0 && p.skillLevel(true, "temp_duration") == 1,
                "disabling experimental switch suspends temporary food duration bonus back to fixed 10s without deleting level");
        p.clearSkillPurchases(true);
        c.skills.experimentalFeatures = true;
        p.setCookingXp(c.progression.toCurve().totalXpForLevel(20) - 1);
        check(SkillEngine.upgrade(p, c, false, 60, "food_shield", 10, false) == -1, "one XP short of level 20 cannot unlock shield");
        p.addCookingXp(1, c.progression.toCurve());
        check(SkillEngine.upgrade(p, c, false, 60, "food_shield", 0, false) == 0 && p.skillSpent(false) == 10
                && SkillEngine.bonus(p, c, false, 60, "food_shield") == 4, "at level 20 the quoted shield can be purchased with 0 XP");
        check(SkillEngine.upgrade(p, c, false, 60, "food_shield", 0, false) == -1, "shield cannot be stacked beyond its cap");
        c.skills.experimentalFeatures = false;
        check(!visible(p, c, false, 60, "food_shield") && SkillEngine.bonus(p, c, false, 60, "food_shield") == 0
                && p.skillLevel(false, "food_shield") == 1 && p.skillSpent(false) == 10, "disabling experiments suspends without refund or destructive edits");
        c.skills.experimentalFeatures = true;
        check(SkillEngine.bonus(p, c, false, 60, "food_shield") == 4, "turning experiments back on restores the shield");
        check(SkillEngine.upgrade(p, c, false, 60, "perfect_chance", 0, false) == 0, "default survival upgrade costs 0 XP");
        c.mastery.enabled = false;
        check(SkillEngine.upgrade(p, c, false, 60, "perfect_chance", 0, false) == -1 && !visible(p, c, false, 60, "perfect_chance")
                && SkillEngine.bonus(p, c, false, 60, "perfect_chance") == 0 && p.skillLevel(false, "perfect_chance") == 1,
                "stars gate both purchases and effects without deleting them");
        c.mastery.enabled = true;
        close(.015, SkillEngine.bonus(p, c, false, 60, "perfect_chance"), "restored star bonus");
        check(SkillEngine.upgrade(p, c, true, 60, "main_slots", 0, false) == 0 && p.skillSpent(true) == 3 && p.skillSpent(false) == 12,
                "Valheim and Vanilla spend the same discovery budget independently");

        // Single-level downgrade rules: 1 XP in survival, 0 in creative, exact historical refund
        check(SkillEngine.downgrade(p, c, true, 60, "main_slots", 0, false) == -1 && p.skillLevel(true, "main_slots") == 1,
                "downgrade requires 1 vanilla XP level in survival");
        check(entry(p, c, true, 60, "main_slots").refundPoints() == 3, "entry exposes exact refund quote");
        check(SkillEngine.downgrade(p, c, true, 60, "main_slots", 1, false) == 1
                && p.skillLevel(true, "main_slots") == 0 && p.skillSpent(true) == 0 && p.skillSpent(false) == 12,
                "downgrade removes 1 level, refunds exact paid points, and isolates modes");
        check(SkillEngine.upgrade(p, c, true, 60, "main_slots", 0, true) == 0 && p.skillSpent(true) == 3,
                "creative upgrade costs 0 XP");

        c.skills.enabled = false;
        check(SkillEngine.upgrade(p, c, false, 60, "health", 10, false) == -1 && SkillEngine.bonus(p, c, false, 60, "food_shield") == 0
                && SkillEngine.downgrade(p, c, false, 60, "food_shield", 10, false) == -1
                && SkillEngine.reset(p, c, false, 20, false) == -1, "disabled attribute system rejects changes without deleting either ledger");
        c.skills.enabled = true;

        var previous = CulinaryRegistries.current();
        try {
            CulinaryRegistries.publish(CulinaryRegistry.EMPTY);
            check(SkillEngine.upgrade(p, c, false, 0, "health", 10, false) == -1, "do not purchase at tiny-pack prices before a catalogue is published");
            CulinaryRegistries.publish(catalogue(0));
            check(SkillEngine.totalPoints(p, c) == 0 && p.skillSpent(false) == 12 && SkillEngine.upgrade(p, c, false, 0, "health", 10, false) == -1,
                    "a genuinely empty catalogue cannot turn orphaned discoveries into spendable points");
            CulinaryRegistries.publish(catalogue(2));
            check(SkillEngine.totalPoints(p, c) == 2 && p.skillSpent(false) == 12 && SkillEngine.upgrade(p, c, false, 2, "health", 10, false) == -1,
                    "catalogue removal retains actual spending and cannot fund more purchases");
            check(SkillEngine.reset(p, c, false, 9, false) == -1 && p.skillSpent(false) == 12, "insufficient vanilla XP (< 10) cannot erase a build");
            int xp = 10;
            int charge = SkillEngine.reset(p, c, false, xp, false);
            check(charge == 10 && xp - charge == 0 && p.skillSpent(false) == 0 && p.skillLevel(false, "food_shield") == 0
                    && SkillEngine.totalPoints(p, c) == 2 && p.skillSpent(true) == 3, "reset at exact XP cost (10) releases current points and does not touch the other mode");
            check(SkillEngine.upgrade(p, c, false, 2, "health", 0, false) == 0, "refunded points are immediately spendable with 0 XP");
            check(SkillEngine.downgrade(p, c, true, 2, "main_slots", 0, true) == 0 && p.skillSpent(true) == 0 && p.skillSpent(false) == 1,
                    "creative downgrade costs 0 XP and only touches its own mode");
            check(SkillEngine.upgrade(p, c, true, 2, "main_slots", 0, true) == -1, "cannot buy 3-point skill with 2 points");
            check(SkillEngine.upgrade(p, c, true, 2, "health", 0, true) == 0 && p.skillSpent(true) == 2, "can buy 2-point skill with 2 points");
            check(SkillEngine.reset(p, c, true, 0, true) == 0 && p.skillSpent(true) == 0 && p.skillSpent(false) == 1,
                    "creative reset costs no XP and clears only its own mode");
        } finally {
            CulinaryRegistries.publish(previous);
        }
    }

    private static void passives() {
        var c = new ServerConfig();
        close(0, SkillEngine.passiveSpeed(1, c), "level 1 is the baseline");
        close(.02, SkillEngine.passiveSpeed(2, c), "first speed increment at level 2");
        close(.001, SkillEngine.passivePerfect(2, c), "first perfect increment at level 2");
        close(.98, SkillEngine.passiveSpeed(50, c), "level 50 not quite capped");
        close(1, SkillEngine.passiveSpeed(51, c), "speed capped at level 51");
        close(.05, SkillEngine.passivePerfect(Integer.MAX_VALUE, c), "perfect capped above 51");
        close(0, SkillEngine.passiveSpeed(Integer.MIN_VALUE, c), "nonpositive levels do not underflow");
        c.skills.enabled = false;
        c.skills.levelPassiveCap = 3;
        c.skills.speedPerLevel = .04;
        c.skills.perfectPerLevel = .002;
        close(.12, SkillEngine.passiveSpeed(20, c), "custom XP passive independent of the attributes toggle");
        close(.006, SkillEngine.passivePerfect(20, c), "custom XP passive cap and perfect increment");
        c.mastery.enabled = false;
        close(0, SkillEngine.passivePerfect(20, c), "stars off means no passive perfect chance");
        close(.12, SkillEngine.passiveSpeed(20, c), "stars do not gate cooking speed");
        c.mastery.enabled = true;
        c.skills.levelPassiveEnabled = false;
        close(0, SkillEngine.passivePerfect(20, c), "passive switch disables perfect");
        close(0, SkillEngine.passiveSpeed(20, c), "passive switch disables speed");
    }

    private static void diskRoundTrip() throws Exception {
        var p = discovered(60);
        var c = new ServerConfig();
        c.skills.autoScaleCosts = false;
        check(SkillEngine.upgrade(p, c, false, 60, "health", 0, false) == 0
                && SkillEngine.upgrade(p, c, false, 60, "health", 0, false) == 0
                && SkillEngine.upgrade(p, c, true, 60, "main_slots", 0, false) == 0 && p.isDirty(), "purchases mark the owning profile dirty");
        var world = Files.createTempDirectory("cj-skill-ledger");
        var store = new ProfileStorage(world);
        var file = store.root().resolve(p.playerId() + ".dat");
        try {
            check(store.save(p) && Files.isRegularFile(file) && !p.isDirty(), "compressed profile written to disk");
            var loaded = new ProfileStorage(world).load(p.playerId());
            c.skills.costMultiplier = 5;
            check(loaded.skillLevel(false, "health") == 2 && loaded.skillSpent(false) == 3 && loaded.skillLevel(true, "main_slots") == 1
                    && loaded.skillSpent(true) == 3 && loaded.skillLevel(true, "health") == 0, "disk ledgers preserve actual prices and mode ownership");
            check(entry(loaded, c, false, 60, "health").nextCost() == 19 && entry(loaded, c, false, 60, "health").refundPoints() == 2
                    && loaded.skillSpent(false) == 3,
                    "new pricing starts at the next purchase while persisted payment stack preserves exact refund");
            check(SkillEngine.downgrade(loaded, c, false, 60, "health", 1, false) == 1
                    && loaded.skillLevel(false, "health") == 1 && loaded.skillSpent(false) == 1
                    && entry(loaded, c, false, 60, "health").refundPoints() == 1 && loaded.isDirty() && store.save(loaded),
                    "downgrade refunds historical Lv.2 payment (2) even after costMultiplier increased");
            loaded = new ProfileStorage(world).load(p.playerId());
            check(loaded.skillLevel(false, "health") == 1 && loaded.skillSpent(false) == 1
                    && loaded.lastSkillPayment(false, "health") == 1, "payment stack survives save/reload after downgrade");
            check(SkillEngine.reset(loaded, c, false, 10, false) == 10 && loaded.isDirty() && store.save(loaded), "reset persisted");
            loaded = new ProfileStorage(world).load(p.playerId());
            check(loaded.skillSpent(false) == 0 && loaded.skillLevel(false, "health") == 0 && loaded.lastSkillPayment(false, "health") == 0
                    && loaded.skillSpent(true) == 3 && loaded.skillLevel(true, "main_slots") == 1, "reset does not resurrect old levels or payments on re-read");

            CompoundTag newer = p.save();
            newer.putInt("schemaVersion", Constants.PROFILE_SCHEMA_VERSION + 1);
            try (var out = Files.newOutputStream(file)) { NbtIo.writeCompressed(newer, out); }
            var readOnly = store.load(p.playerId());
            check(readOnly.schemaVersion() == Constants.PROFILE_SCHEMA_VERSION + 1 && SkillEngine.totalPoints(readOnly, c) == 60,
                    "newer profiles remain readable for projections");
            for (boolean valheim : MODES) {
                check(SkillEngine.upgrade(readOnly, c, valheim, 60, "eating_speed", 10, false) == -1, "read-only profiles reject an affordable purchase");
                check(SkillEngine.downgrade(readOnly, c, valheim, 60, valheim ? "main_slots" : "health", 10, false) == -1
                        && SkillEngine.downgrade(readOnly, c, valheim, 60, valheim ? "main_slots" : "health", 0, true) == -1,
                        "read-only profiles reject downgrades");
                check(SkillEngine.reset(readOnly, c, valheim, 20, false) == -1 && SkillEngine.reset(readOnly, c, valheim, 0, true) == -1,
                        "neither paid nor creative resets may mutate a future schema");
                check(readOnly.skillSpent(valheim) == 3 && readOnly.skillLevel(valheim, "eating_speed") == 0,
                        "refused requests do not charge points or clear the ledger");
            }
            check(!readOnly.isDirty() && readOnly.skillLevel(false, "health") == 2 && readOnly.skillLevel(true, "main_slots") == 1,
                    "both future-schema builds remain intact without scheduling a write");

            var legacy = discovered(1);
            legacy.setCookingXp(125);
            CompoundTag old = legacy.save();
            old.putInt("schemaVersion", 1);
            old.putBoolean("skillsActive", true);
            old.putString("skillMode", "valheim");
            var effects = new CompoundTag();
            effects.putDouble("health", 12);
            old.put("skillBonuses", effects);
            old.putString("other_addon", "keep");
            try (var out = Files.newOutputStream(file)) { NbtIo.writeCompressed(old, out); }
            var migrated = store.load(p.playerId());
            var saved = migrated.save();
            check(migrated.schemaVersion() == Constants.PROFILE_SCHEMA_VERSION && migrated.isDirty() && migrated.cookingXp() == 125
                    && SkillEngine.totalPoints(migrated, c) == 1 && migrated.skillSpent(true) == 0 && migrated.skillSpent(false) == 0,
                    "legacy discoveries and XP survive without inventing prices from old effects");
            check(!saved.contains("skillsActive") && !saved.contains("skillMode") && !saved.contains("skillBonuses")
                    && saved.getString("other_addon").equals("keep"), "migration discards only superseded aggregate fields");
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(store.root());
            Files.deleteIfExists(store.root().getParent());
            Files.deleteIfExists(world);
        }
    }

    private static CulinaryRegistry catalogue(int size) throws ReflectiveOperationException {
        Map<ResourceLocation, MealEntry> meals = new LinkedHashMap<>();
        for (int i = 0; i < size; i++) {
            ResourceLocation id = id(i);
            meals.put(id, new MealEntry(id, null, "test", List.of(), Set.of(), Set.of(), FoodCategory.OTHER_FOOD, 4, .2F));
        }
        var constructor = CulinaryRegistry.class.getDeclaredConstructor(Map.class, List.class, CulinaryAudit.class,
                List.class, Map.class, Map.class);
        constructor.setAccessible(true);
        return constructor.newInstance(meals, List.copyOf(meals.values()), CulinaryAudit.EMPTY, List.of(), Map.of(), Map.of());
    }

    private static ResourceLocation id(int i) { return ResourceLocation.parse("test:dish_" + i); }

    private static CulinaryProfile discovered(int count) {
        var p = new CulinaryProfile(new UUID(1, 2));
        for (int i = 0; i < count; i++) p.meal(id(i)).discover(1);
        return p;
    }

    private static SkillEngine.Entry entry(CulinaryProfile p, ServerConfig c, boolean valheim, int n, String id) {
        return SkillEngine.entries(p, c, valheim, n).stream().filter(e -> id.equals(e.id())).findFirst().orElseThrow();
    }

    private static boolean visible(CulinaryProfile p, ServerConfig c, boolean valheim, int n, String id) {
        return SkillEngine.entries(p, c, valheim, n).stream().anyMatch(e -> id.equals(e.id()));
    }

    private static void close(double expected, double actual, String message) {
        check(Math.abs(expected - actual) < 1e-9, message + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
