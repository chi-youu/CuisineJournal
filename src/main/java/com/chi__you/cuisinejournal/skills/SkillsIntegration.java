package com.chi__you.cuisinejournal.skills;

import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.config.ServerConfig;
import com.chi__you.cuisinejournal.culinary.CulinaryProfile;
import com.chi__you.cuisinejournal.culinary.ProfileManager;
import com.chi__you.cuisinejournal.food.*;
import com.chi__you.cuisinejournal.network.Network;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Applies persisted skill purchases and publishes their authoritative client view. */
public final class SkillsIntegration {
    private static final Map<UUID, Boolean> MODES = new HashMap<>();
    private static final Map<UUID, Float> SHIELDS = new HashMap<>();
    private static final Map<UUID, Float> SHIELD_CAPACITIES = new HashMap<>();
    private static final Map<UUID, Long> REFILLS = new HashMap<>();
    private static final Set<UUID> SYNC_PENDING = new HashSet<>();
    private static final Set<UUID> RECONCILE_PENDING = new HashSet<>();

    private SkillsIntegration() {}

    /** Coalesces page-only refreshes such as newly discovered dishes. */
    public static void requestSync(ServerPlayer player) {
        SYNC_PENDING.add(player.getUUID());
    }

    /** Coalesces updates that also change derived gameplay attributes. */
    public static void requestReconcile(ServerPlayer player) {
        UUID id = player.getUUID();
        SYNC_PENDING.add(id);
        RECONCILE_PENDING.add(id);
    }

    public static void tick(ServerPlayer player) {
        ProfileManager manager = ProfileManager.get();
        if (manager == null) return;
        ((VanillaSkillNutrition.NutritionOwner) player.getFoodData()).cuisinejournal$owner(player);

        UUID id = player.getUUID();
        boolean valheim = CuisineFoodRuntime.active();
        boolean modeNeedsReconcile = updateMode(player, valheim);
        boolean reconcile = modeNeedsReconcile || RECONCILE_PENDING.remove(id);
        boolean refresh = SYNC_PENDING.remove(id);
        CulinaryProfile profile = manager.of(player);
        ServerConfig config = ConfigManager.server();
        if (reconcile) reconcileGameplay(player, profile, config, valheim);
        boolean shieldChanged = updateShield(player);
        if (!valheim) VanillaSkillNutrition.sendIfChanged(player);
        if (reconcile || refresh || shieldChanged) sync(player);
    }

    /** Reconciles skill-dependent attributes after a catalogue or config publication. */
    public static void reconcile(ServerPlayer player) {
        ProfileManager manager = ProfileManager.get();
        if (manager == null) return;
        UUID id = player.getUUID();
        boolean valheim = CuisineFoodRuntime.active();
        updateMode(player, valheim);
        SYNC_PENDING.remove(id);
        RECONCILE_PENDING.remove(id);
        reconcileGameplay(player, manager.of(player), ConfigManager.server(), valheim);
        updateShield(player);
        if (!valheim) VanillaSkillNutrition.sendIfChanged(player);
        sync(player);
    }

    public static void sync(ServerPlayer player) {
        ProfileManager manager = ProfileManager.get();
        if (manager == null) return;
        CulinaryProfile profile = manager.of(player);
        ServerConfig config = ConfigManager.server();
        boolean valheim = CuisineFoodRuntime.active();
        int dishCount = com.chi__you.cuisinejournal.recipe.CulinaryRegistries.current().size();
        int cookingLevel = profile.cookingLevel(config.progression.toCurve());
        double cookingSpeed = SkillEngine.passiveSpeed(cookingLevel, config)
                + SkillEngine.bonus(profile, config, valheim, dishCount, "cooking_speed");
        double perfect = SkillEngine.passivePerfect(cookingLevel, config)
                + SkillEngine.bonus(profile, config, valheim, dishCount, "perfect_chance");
        Network.toPlayer(player, new SkillPackets.SyncState(
                config.skills.enabled, config.skills.levelPassiveEnabled, config.skills.experimentalFeatures,
                valheim, SkillEngine.totalPoints(profile, config), profile.skillSpent(valheim),
                config.skills.resetExperienceLevels, 0, config.skills.downgradeXpCost,
                config.skills.levelPassiveCap,
                config.skills.speedPerLevel, config.skills.perfectPerLevel,
                SkillEngine.entries(profile, config, valheim, dishCount), cookingSpeed, perfect,
                SkillEngine.bonus(profile, config, valheim, dishCount, "eating_speed"),
                SHIELDS.getOrDefault(player.getUUID(), 0F),
                valheim ? CuisineFoodCapacity.ordinary(player) : 0,
                valheim ? CuisineFoodCapacity.temporary(player) : 0,
                VanillaSkillNutrition.hungerCap(player), VanillaSkillNutrition.saturationCap(player)));
    }

    public static boolean upgrade(ServerPlayer player, String skillId) {
        ProfileManager manager = ProfileManager.get();
        if (manager == null) return false;
        boolean valheim = CuisineFoodRuntime.active();
        boolean modeNeedsReconcile = updateMode(player, valheim);
        ServerConfig config = ConfigManager.server();
        CulinaryProfile profile = manager.of(player);
        int dishCount = com.chi__you.cuisinejournal.recipe.CulinaryRegistries.current().size();
        if (player.isDeadOrDying()) {
            if (modeNeedsReconcile) reconcile(player);
            else sync(player);
            return false;
        }
        int xpCost = SkillEngine.upgrade(profile, config, valheim, dishCount, skillId,
                player.experienceLevel, player.isCreative());
        if (xpCost < 0) {
            if (modeNeedsReconcile) {
                reconcileGameplay(player, profile, config, valheim);
                updateShield(player);
            }
            sync(player);
            return false;
        }
        if (xpCost > 0) player.giveExperienceLevels(-xpCost);
        reconcileGameplay(player, profile, config, valheim);
        updateShield(player);
        if (!valheim) VanillaSkillNutrition.sendIfChanged(player);
        sync(player);
        return true;
    }

    public static boolean downgrade(ServerPlayer player, String skillId) {
        ProfileManager manager = ProfileManager.get();
        if (manager == null) return false;
        boolean valheim = CuisineFoodRuntime.active();
        boolean modeNeedsReconcile = updateMode(player, valheim);
        ServerConfig config = ConfigManager.server();
        CulinaryProfile profile = manager.of(player);
        int dishCount = com.chi__you.cuisinejournal.recipe.CulinaryRegistries.current().size();
        if (player.isDeadOrDying() || (valheim && CuisineFoodService.state(player).isReadOnly())) {
            if (modeNeedsReconcile) reconcile(player);
            else sync(player);
            return false;
        }
        int xpCost = SkillEngine.downgrade(profile, config, valheim, dishCount, skillId,
                player.experienceLevel, player.isCreative());
        if (xpCost < 0) {
            if (modeNeedsReconcile) {
                reconcileGameplay(player, profile, config, valheim);
                updateShield(player);
            }
            sync(player);
            return false;
        }
        if (xpCost > 0) player.giveExperienceLevels(-xpCost);
        if ("food_shield".equals(skillId)) {
            SHIELDS.remove(player.getUUID());
            delayShieldRefill(player);
        }
        reconcileGameplay(player, profile, config, valheim);
        updateShield(player);
        if (!valheim) VanillaSkillNutrition.sendIfChanged(player);
        sync(player);
        return true;
    }

    public static int reset(ServerPlayer player) {
        ProfileManager manager = ProfileManager.get();
        if (manager == null) return 0;
        boolean valheim = CuisineFoodRuntime.active();
        boolean modeNeedsReconcile = updateMode(player, valheim);
        if (player.isDeadOrDying() || valheim && CuisineFoodService.state(player).isReadOnly()) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("当前状态无法洗点。"), false);
            if (modeNeedsReconcile) reconcile(player);
            return 0;
        }

        ServerConfig config = ConfigManager.server();
        CulinaryProfile profile = manager.of(player);
        int experience = player.experienceLevel;
        int cost = SkillEngine.reset(profile, config, valheim, experience, player.isCreative());
        if (cost < 0) {
            int required = Math.max(0, config.skills.resetExperienceLevels);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "洗点需要" + required + "级原版经验。"), false);
            if (modeNeedsReconcile) reconcile(player);
            else sync(player);
            return 0;
        }

        if (cost > 0) player.giveExperienceLevels(-cost);
        SHIELDS.remove(player.getUUID());
        delayShieldRefill(player);
        reconcileGameplay(player, profile, config, valheim);
        updateShield(player);
        if (!valheim) VanillaSkillNutrition.sendIfChanged(player);
        sync(player);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                "技能已重置，技能点已退还，已消耗" + cost + "级原版经验。"), false);
        return 1;
    }

    public static float absorb(ServerPlayer player, float damage) {
        if (damage <= 0 || ProfileManager.get() == null) return damage;
        UUID id = player.getUUID();
        float shield = SHIELDS.getOrDefault(id, 0F);
        float capacity = SHIELD_CAPACITIES.getOrDefault(id, 0F);
        if (player.isDeadOrDying() || capacity <= 0) {
            SHIELDS.remove(id);
            if (shield > 0) sync(player);
            return damage;
        }
        shield = Math.min(shield, capacity);
        float remaining = CookingSkills.shieldRemaining(shield, damage);
        if (Float.compare(remaining, shield) != 0) {
            SHIELDS.put(id, remaining);
            sync(player);
        }
        return CookingSkills.shieldDamage(shield, damage);
    }

    private static boolean updateShield(ServerPlayer player) {
        UUID id = player.getUUID();
        float before = SHIELDS.getOrDefault(id, 0F);
        if (player.isDeadOrDying()) {
            SHIELDS.remove(id);
            REFILLS.remove(id);
            return before > 0;
        }

        float capacity = SHIELD_CAPACITIES.getOrDefault(id, 0F);
        if (capacity <= 0) {
            SHIELDS.remove(id);
            return before > 0;
        }

        float current = Math.min(before, capacity);
        long now = player.server.overworld().getGameTime();
        long next = REFILLS.computeIfAbsent(id,
                ignored -> Math.max(now + 200, player.getPersistentData().getLong("cuisinejournal:shield_next_refill")));
        if (now >= next) {
            current = capacity;
            long refill = now + 200;
            REFILLS.put(id, refill);
            player.getPersistentData().putLong("cuisinejournal:shield_next_refill", refill);
        }
        if (current > 0) SHIELDS.put(id, current);
        else SHIELDS.remove(id);
        return Float.compare(before, current) != 0;
    }

    private static void refreshShieldCapacity(ServerPlayer player, CulinaryProfile profile,
                                              ServerConfig config, boolean valheim, int dishCount) {
        UUID id = player.getUUID();
        float capacity = config.skills.enabled && config.skills.experimentalFeatures
                ? (float) Math.max(0, SkillEngine.bonus(profile, config, valheim, dishCount, "food_shield")) : 0;
        if (capacity > 0) SHIELD_CAPACITIES.put(id, capacity);
        else SHIELD_CAPACITIES.remove(id);
    }

    private static void delayShieldRefill(ServerPlayer player) {
        long next = player.server.overworld().getGameTime() + 200;
        REFILLS.put(player.getUUID(), next);
        player.getPersistentData().putLong("cuisinejournal:shield_next_refill", next);
    }

    private static boolean updateMode(ServerPlayer player, boolean valheim) {
        UUID id = player.getUUID();
        Boolean previous = MODES.put(id, valheim);
        if (previous == null) return true;
        if (previous == valheim) return false;
        SHIELDS.remove(id);
        CuisineFoodService.clear(player);
        delayShieldRefill(player);
        return true;
    }

    private static void reconcileGameplay(ServerPlayer player, CulinaryProfile profile,
                                          ServerConfig config, boolean valheim) {
        VanillaSkillNutrition.reconcile(player);
        int dishCount = com.chi__you.cuisinejournal.recipe.CulinaryRegistries.current().size();
        refreshShieldCapacity(player, profile, config, valheim, dishCount);
        if (valheim) FoodCapacityReconciliation.apply(player);
        else CuisineFoodSync.send(player);
        player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
    }

    public static void forget(ServerPlayer player) {
        UUID id = player.getUUID();
        MODES.remove(id);
        SYNC_PENDING.remove(id);
        RECONCILE_PENDING.remove(id);
        SHIELDS.remove(id);
        SHIELD_CAPACITIES.remove(id);
        VanillaSkillNutrition.forget(player);
        if (REFILLS.containsKey(id))
            player.getPersistentData().putLong("cuisinejournal:shield_next_refill", REFILLS.remove(id));
    }

    public static void clear() {
        MODES.clear();
        SYNC_PENDING.clear();
        RECONCILE_PENDING.clear();
        SHIELDS.clear();
        SHIELD_CAPACITIES.clear();
        REFILLS.clear();
        VanillaSkillNutrition.clear();
    }
}
