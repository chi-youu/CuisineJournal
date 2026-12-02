package com.chi__you.cuisinejournal.skills;

import com.chi__you.cuisinejournal.config.ServerConfig;
import com.chi__you.cuisinejournal.food.CuisineFoodCapacity;
import com.chi__you.cuisinejournal.culinary.CulinaryProfile;
import com.chi__you.cuisinejournal.mastery.CategoryMastery;
import com.chi__you.cuisinejournal.mastery.MasteryRank;
import com.chi__you.cuisinejournal.progression.ProductionQuality;

import java.util.UUID;

public final class CookingSkillsTest {
    private static int checks;

    public static void main(String[] args) {
        perfectProbabilityDerivation();
        levelPassivesRespectTheirSwitches();
        temporaryDurationAndEatingSpeed();
        skillStarCapsAreRemoved();
        shieldAbsorptionRemainsIndependent();
        System.out.println("CookingSkillsTest: " + checks + " checks passed");
    }

    private static void perfectProbabilityDerivation() {
        close(0.01, CookingSkills.minimumPerfectChance(0.01, 0), "base perfect floor");
        close(0.02, CookingSkills.minimumPerfectChance(0.01, 0.04), "extra perfect smoothly raises the floor");
        close(0.15, CookingSkills.minimumPerfectChance(0.01, 1), "derived perfect floor has a 15 percent cap");
        close(0, CookingSkills.minimumPerfectChance(-0.2, 0), "negative base floors clamp to zero");
        close(0.01, CookingSkills.minimumPerfectChance(0.01, -0.5), "negative bonuses do not lower the base floor");
        close(0.01, CookingSkills.minimumPerfectChance(Double.NaN, 0), "invalid base floor uses the default one percent floor");

        close(0.01, CookingSkills.batchPenalty(0), "base per-item batch penalty");
        close(0.006, CookingSkills.batchPenalty(0.1), "extra perfect gently reduces batch penalty");
        close(0.004, CookingSkills.batchPenalty(0.5), "batch penalty has a 0.4 percent minimum");

        double extraPerfect = 0.1;
        double floor = CookingSkills.minimumPerfectChance(0.01, extraPerfect);
        double penalty = CookingSkills.batchPenalty(extraPerfect);
        close(0.088, ProductionQuality.chance(0.1, false, 3, floor, penalty),
                "batch probability uses the derived per-item penalty");
        close(floor, ProductionQuality.chance(0.1, false, 20, floor, penalty),
                "large batches retain the skill-adjusted probability floor");
        close(0.12, ProductionQuality.chance(0.02 + extraPerfect, false, 1, floor, penalty),
                "perfect bonuses add to the normal chance before applying the floor");
    }

    private static void levelPassivesRespectTheirSwitches() {
        var profile = new CulinaryProfile(new UUID(0, 1));
        profile.setCookingXp(263);
        var config = new ServerConfig();
        config.skills.enabled = false;

        close(0.04, CookingSkills.passiveSpeed(profile, config),
                "level speed passive remains active when attribute purchases are disabled");
        close(0.002, CookingSkills.perfectChance(profile, config),
                "level perfect passive remains active when attribute purchases are disabled");

        config.skills.levelPassiveEnabled = false;
        close(0, CookingSkills.passiveSpeed(profile, config), "level passive switch disables speed");
        close(0, CookingSkills.perfectChance(profile, config), "level passive switch disables perfect chance");

        config.skills.levelPassiveEnabled = true;
        config.mastery.enabled = false;
        close(0, CookingSkills.perfectChance(profile, config), "disabled stars suppress level perfect chance");
    }

    private static void temporaryDurationAndEatingSpeed() {
        close(0.95, CookingSkills.eatingDurationMultiplier(0.05), "eating speed is a positive duration reduction");
        close(0.1, CookingSkills.eatingDurationMultiplier(1.5), "eating duration remains at least one tenth");
        close(1, CookingSkills.eatingDurationMultiplier(Double.NaN), "invalid eating reduction leaves duration unchanged");

        int baseTicks = CuisineFoodCapacity.TEMPORARY_TICKS;
        check(CookingSkills.temporaryTicks(baseTicks, 0) == baseTicks, "temporary foods keep their base duration without upgrades");
        check(CookingSkills.temporaryTicks(baseTicks, 2.5) == baseTicks + 50, "temporary duration bonus adds seconds");
        check(CookingSkills.temporaryTicks(baseTicks, -20) == 20, "temporary duration keeps the one-second minimum");
        check(CookingSkills.temporaryTicks(baseTicks, Double.NaN) == baseTicks, "invalid duration bonus is ignored");
    }

    private static void skillStarCapsAreRemoved() {
        var config = new ServerConfig();
        check(config.mastery.toCurve().rankFor(300).ordinal() == MasteryRank.highestIndex(),
                "per-dish mastery can reach five stars through practice alone");
        check(ProductionQuality.stars(5, false) == MasteryRank.highestIndex(),
                "production quality keeps the natural five-star result");
        check(CategoryMastery.rankCap(0, 10) == 1 && CategoryMastery.rankCap(10, 10) == 5,
                "subcategory coverage caps remain unchanged");
    }

    private static void shieldAbsorptionRemainsIndependent() {
        close(0, CookingSkills.shieldDamage(4, 3), "shield fully absorbs smaller damage");
        close(1, CookingSkills.shieldRemaining(4, 3), "shield retains unspent points");
        close(3, CookingSkills.shieldDamage(4, 7), "excess damage reaches health");
        close(0, CookingSkills.shieldRemaining(4, 7), "shield depletes after larger damage");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    private static void close(double expected, double actual, String message) {
        if (Math.abs(expected - actual) >= 1e-6) {
            throw new AssertionError(message + ": expected " + expected + " but got " + actual);
        }
        checks++;
    }
}
