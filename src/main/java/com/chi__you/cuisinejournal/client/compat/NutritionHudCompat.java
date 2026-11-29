package com.chi__you.cuisinejournal.client.compat;

import com.chi__you.cuisinejournal.CuisineJournalLog;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;

/** AppleSkin remains optional; its display preferences also govern our overflow extension. */
public final class NutritionHudCompat {
    public record Preview(int hunger, float saturation) {}
    private static boolean warned;
    private NutritionHudCompat() {}

    private static final class Installed {
        static final AppleSkinHud HUD = new AppleSkinHud(NutritionHudCompat.class.getClassLoader());
    }

    public static boolean saturationVisible() {
        return !ModList.get().isLoaded("appleskin") || Installed.HUD.saturationVisible();
    }

    public static Preview preview(Player player) {
        if (!ModList.get().isLoaded("appleskin")) return null;
        return Installed.HUD.preview(player, Minecraft.getInstance().gui.getGuiTicks());
    }

    static final class AppleSkinHud {
        private final BooleanValue saturation, showPreview;
        private final HeldFood heldFood;
        private Integer failedTick;

        AppleSkinHud(ClassLoader loader) {
            saturation = option(loader, "SHOW_SATURATION_OVERLAY");
            showPreview = option(loader, "SHOW_FOOD_VALUES_OVERLAY");
            heldFood = HeldFood.bind(loader);
        }

        boolean saturationVisible() { return enabled(saturation, true); }

        Preview preview(Player player, int guiTick) {
            if (heldFood == null || !enabled(showPreview, false) || (failedTick != null && failedTick == guiTick)) return null;
            try {
                Object result = heldFood.result.invoke(heldFood.cache, guiTick, player);
                if (result == null) return null;
                var food = (FoodProperties) heldFood.modified.get(result);
                return food == null ? null : new Preview(food.nutrition(), food.saturation());
            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                // An event listener can fail transiently. Do not dispatch it again in this frame's tick.
                failedTick = guiTick;
                warn(failure);
                return null;
            }
        }

        private static BooleanValue option(ClassLoader loader, String name) {
            try {
                return (BooleanValue) loader.loadClass("squeek.appleskin.ModConfig").getField(name).get(null);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                warn(failure);
                return null;
            }
        }

        private static boolean enabled(BooleanValue option, boolean fallback) {
            if (option == null) return fallback;
            try {
                return option.get();
            } catch (RuntimeException failure) {
                warn(failure);
                return fallback;
            }
        }
    }

    /** Use the same cache as AppleSkin's overlays so FoodValuesEvent runs once per queried hand per GUI tick. */
    private record HeldFood(Object cache, Method result, Field modified) {
        static HeldFood bind(ClassLoader loader) {
            try {
                var field = loader.loadClass("squeek.appleskin.client.HUDOverlayHandler").getDeclaredField("heldFood");
                field.setAccessible(true);
                var result = field.getType().getMethod("result", int.class, Player.class);
                var modified = result.getReturnType().getField("modifiedFoodProperties");
                if (modified.getType() != FoodProperties.class) throw new NoSuchFieldException(modified.toString());
                return new HeldFood(field.get(null), result, modified);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                warn(failure);
                return null;
            }
        }
    }

    private static void warn(Throwable failure) {
        if (warned) return;
        warned = true;
        CuisineJournalLog.LOGGER.warn("Cannot read optional AppleSkin overflow display settings or held food", failure);
    }
}
