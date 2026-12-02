package com.chi__you.cuisinejournal.skills;

import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.config.ServerConfig;
import com.chi__you.cuisinejournal.culinary.CulinaryProfile;
import com.chi__you.cuisinejournal.culinary.ProfileManager;
import com.chi__you.cuisinejournal.culinary.LevelCurve;
import com.chi__you.cuisinejournal.food.CuisineFoodRuntime;
import com.chi__you.cuisinejournal.recipe.CulinaryRegistries;
import net.minecraft.server.level.ServerPlayer;
import java.util.Map;
import java.util.WeakHashMap;

/** Skill values and the gameplay calculations derived from them. */
public final class CookingSkills {
    private CookingSkills() {}

    private record CachedCookingLevel(long xp, int base, int linear, int quadratic, int maxLevel, int level) {}
    private static final Map<CulinaryProfile, CachedCookingLevel> LEVELS = new WeakHashMap<>();

    private static synchronized int cookingLevel(CulinaryProfile profile, ServerConfig config) {
        long xp = profile.cookingXp();
        var progression = config.progression;
        var cached = LEVELS.get(profile);
        if (cached != null && cached.xp() == xp && cached.base() == progression.levelCurveBase
                && cached.linear() == progression.levelCurveLinear
                && cached.quadratic() == progression.levelCurveQuadratic
                && cached.maxLevel() == progression.maxLevel) {
            return cached.level();
        }
        int level = profile.cookingLevel(new LevelCurve(progression.levelCurveBase, progression.levelCurveLinear,
                progression.levelCurveQuadratic, progression.maxLevel));
        LEVELS.put(profile, new CachedCookingLevel(xp, progression.levelCurveBase, progression.levelCurveLinear,
                progression.levelCurveQuadratic, progression.maxLevel, level));
        return level;
    }

    public static double bonus(CulinaryProfile profile, ServerConfig config, String id) {
        if (profile == null || config == null) return 0;
        return SkillEngine.bonus(profile, config, CuisineFoodRuntime.active(),
                CulinaryRegistries.current().size(), id);
    }

    public static double bonus(CulinaryProfile profile, String id) {
        return bonus(profile, ConfigManager.server(), id);
    }

    public static double bonus(ServerPlayer player, String id) {
        var profiles = ProfileManager.get();
        return profiles == null ? 0 : bonus(profiles.of(player), id);
    }

    public static double passiveSpeed(CulinaryProfile profile, ServerConfig config) {
        if (profile == null || config == null || !config.skills.levelPassiveEnabled) return 0;
        return SkillEngine.passiveSpeed(cookingLevel(profile, config), config);
    }

    public static double perfectChance(CulinaryProfile profile, ServerConfig config) {
        if (profile == null || config == null || !config.mastery.enabled) return 0;
        double extra = bonus(profile, config, "perfect_chance");
        return config.skills.levelPassiveEnabled
                ? extra + SkillEngine.passivePerfect(cookingLevel(profile, config), config)
                : extra;
    }

    public static double minimumPerfectChance(double baseFloor, double extraPerfect) {
        double base = Double.isFinite(baseFloor) ? Math.max(0, baseFloor) : 0.01;
        double extra = Double.isFinite(extraPerfect) ? Math.max(0, extraPerfect) : 0;
        return Math.max(0, Math.min(0.15, base + extra * 0.25));
    }

    public static double batchPenalty(double extraPerfect) {
        double extra = Double.isFinite(extraPerfect) ? Math.max(0, extraPerfect) : 0;
        return Math.max(0.004, 0.01 - extra * 0.04);
    }

    public static int temporaryTicks(ServerPlayer player) {
        return temporaryTicks(com.chi__you.cuisinejournal.food.CuisineFoodCapacity.TEMPORARY_TICKS,
                bonus(player, "temp_duration"));
    }

    public static int temporaryTicks(int originalTicks, double extraSeconds) {
        double extra = Double.isFinite(extraSeconds) ? extraSeconds : 0;
        return Math.max(20, (int) Math.round(originalTicks + extra * 20));
    }

    public static double eatingDurationMultiplier(CulinaryProfile profile) {
        return eatingDurationMultiplier(bonus(profile, "eating_speed"));
    }

    public static double eatingDurationMultiplier(double reduction) {
        return Math.max(0.1, 1 - (Double.isFinite(reduction) ? reduction : 0));
    }

    public static float shieldRemaining(float shield, float damage) {
        return Math.max(0, shield - Math.max(0, damage));
    }

    public static float shieldDamage(float shield, float damage) {
        return Math.max(0, damage - Math.max(0, shield));
    }
}
