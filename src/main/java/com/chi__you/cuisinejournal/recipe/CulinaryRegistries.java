package com.chi__you.cuisinejournal.recipe;

import com.chi__you.cuisinejournal.CuisineJournalLog;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Collection;
import java.util.List;

/**
 * Holds the server's current {@link CulinaryRegistry}.
 *
 * <p>Swapped atomically at the end of a recipe reload so a datapack reload
 * mid-session never exposes a half-built registry to a journal that is already
 * open. If a rebuild throws, the previous registry stays in place rather
 * than the server losing its journal entirely.</p>
 */
public final class CulinaryRegistries {
    private static volatile CulinaryRegistry current = CulinaryRegistry.EMPTY;

    private CulinaryRegistries() {
    }

    public static CulinaryRegistry current() {
        return current;
    }

    public static Runnable rollbackPoint() {
        var previous = current;
        var hosts = HostItemAvailability.rollbackPoint();
        var fluids = FluidRecipeBridge.rollbackPoint();
        return () -> { current = previous; hosts.run(); fluids.run(); };
    }

    public static void rebuild(Collection<? extends RecipeHolder<?>> recipes,
                               RegistryAccess registryAccess,
                               EligibilityRules rules,
                               List<FoodCategory> dishCategories) {
        publish(prepare(recipes, registryAccess, rules, dishCategories));
    }

    public static void publish(CulinaryRegistry prepared) { current = prepared; }

    public static CulinaryRegistry prepare(Collection<? extends RecipeHolder<?>> recipes,
                               RegistryAccess registryAccess,
                               EligibilityRules rules,
                               List<FoodCategory> dishCategories) {
        Runnable restoreHost=HostItemAvailability.rollbackPoint(), restoreFluids=FluidRecipeBridge.rollbackPoint();
        try {
            return CulinaryRegistry.build(recipes, registryAccess, rules, dishCategories);
        } catch (RuntimeException | LinkageError failure) {
            restoreHost.run(); restoreFluids.run();
            CuisineJournalLog.LOGGER.error(
                    "Failed to rebuild the culinary registry. Keeping the previous one with {} "
                            + "dishes; cooking is unaffected.", current.size(), failure);
            throw new IllegalStateException("Culinary registry rebuild failed",failure);
        }
    }

    /** Called on server shutdown so a singleplayer world does not leak into the next one. */
    public static void clear() {
        current = CulinaryRegistry.EMPTY;
    }
}
