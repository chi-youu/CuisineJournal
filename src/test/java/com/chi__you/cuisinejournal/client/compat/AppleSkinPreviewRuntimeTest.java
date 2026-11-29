package com.chi__you.cuisinejournal.client.compat;

import com.electronwill.nightconfig.core.CommentedConfig;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.config.IConfigSpec.ILoadedConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.*;

public final class AppleSkinPreviewRuntimeTest {
    @Test void unavailableContractIsBoundOnlyOnce() {
        var attempts = new AtomicInteger();
        var missingHost = new ClassLoader(getClass().getClassLoader()) {
            @Override public Class<?> loadClass(String name) throws ClassNotFoundException {
                if (name.startsWith("squeek.appleskin.")) {
                    attempts.incrementAndGet();
                    throw new ClassNotFoundException(name);
                }
                return super.loadClass(name);
            }
        };
        var hud = new NutritionHudCompat.AppleSkinHud(missingHost);
        int initial = attempts.get();
        assertTrue(initial > 0);
        for (int tick = 1; tick <= 40; tick++) {
            assertNull(hud.preview(null, tick));
            assertTrue(hud.saturationVisible());
        }
        assertEquals(initial, attempts.get(), "no further lookup on later frames or ticks");
    }

    @Test void releaseCacheUsesEffectiveHandsAndEventValuesAcrossOverlays() throws Exception {
        String path = System.getenv("CUISINEJOURNAL_APPLESKIN_JAR");
        assumeTrue(path != null, "Supply the AppleSkin release JAR for host behavior");
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        URL release = Path.of(path).toUri().toURL();
        try (var loader = new URLClassLoader(new URL[]{release}, getClass().getClassLoader())) {
            Class<?> config = loader.loadClass("squeek.appleskin.ModConfig");
            assertEquals(release, config.getProtectionDomain().getCodeSource().getLocation());
            var spec = (ModConfigSpec) config.getField("SPEC").get(null);
            var data = CommentedConfig.inMemory();
            spec.correct(data);
            var ctor = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(
                    CommentedConfig.class, Path.class, net.neoforged.fml.config.ModConfig.class);
            ctor.setAccessible(true);
            spec.acceptConfig((ILoadedConfig) ctor.newInstance(data, null, null));
            spec.afterReload();
            var saturation = (ModConfigSpec.BooleanValue) config.getField("SHOW_SATURATION_OVERLAY").get(null);
            var preview = (ModConfigSpec.BooleanValue) config.getField("SHOW_FOOD_VALUES_OVERLAY").get(null);
            var offhand = (ModConfigSpec.BooleanValue) config.getField("SHOW_FOOD_VALUES_OVERLAY_WHEN_OFFHAND").get(null);
            @SuppressWarnings("unchecked")
            Class<Event> event = (Class<Event>) loader.loadClass("squeek.appleskin.api.event.FoodValuesEvent").asSubclass(Event.class);
            var stackField = event.getField("itemStack");
            var modified = event.getField("modifiedFoodProperties");
            var cacheField = loader.loadClass("squeek.appleskin.client.HUDOverlayHandler").getDeclaredField("heldFood");
            cacheField.setAccessible(true);
            var hostCache = cacheField.get(null);
            var hostResult = cacheField.getType().getMethod("result", int.class, Player.class);
            var hud = new NutritionHudCompat.AppleSkinHud(loader);
            var player = mock(ServerPlayer.class);
            var bread = new ItemStack(Items.BREAD);
            var apple = new ItemStack(Items.APPLE);
            when(player.getMainHandItem()).thenReturn(bread);
            when(player.getOffhandItem()).thenReturn(apple);
            when(player.canEat(false)).thenReturn(true);
            when(player.canEat(true)).thenReturn(true);
            var queried = new ArrayList<ItemStack>();
            var breadFood = new FoodProperties.Builder().nutrition(4).saturationModifier(.6875F).build();
            var appleFood = new FoodProperties.Builder().nutrition(3).saturationModifier(.25F).alwaysEdible().build();
            Consumer<Event> listener = value -> {
                try {
                    var stack = (ItemStack) stackField.get(value);
                    queried.add(stack);
                    modified.set(value, stack == bread ? breadFood : appleFood);
                } catch (IllegalAccessException failure) { throw new AssertionError(failure); }
            };
            NeoForge.EVENT_BUS.addListener(event, listener);
            try {
                var mainValue = new NutritionHudCompat.Preview(4, 5.5F);
                assertNotNull(hostResult.invoke(hostCache, 10, player)); // ordinary overlay reads first
                assertEquals(mainValue, hud.preview(player, 10));
                assertEquals(mainValue, hud.preview(player, 10));
                assertEquals(List.of(bread), queried);
                assertEquals(23, 19 + hud.preview(player, 10).hunger());

                preview.set(false);
                assertNull(hud.preview(player, 10));
                assertNull(hud.preview(player, 11));
                saturation.set(false);
                assertFalse(hud.saturationVisible());
                preview.set(true);
                assertEquals(mainValue, hud.preview(player, 11)); // overflow reads first this time
                assertNotNull(hostResult.invoke(hostCache, 11, player));
                assertEquals(List.of(bread, bread), queried);
                saturation.set(true);
                assertTrue(hud.saturationVisible());

                when(player.canEat(false)).thenReturn(false); // full: only event-modified apple is always edible
                queried.clear();
                assertEquals(new NutritionHudCompat.Preview(3, 1.5F), hud.preview(player, 12));
                assertNotNull(hostResult.invoke(hostCache, 12, player));
                assertEquals(List.of(bread, apple), queried);
                offhand.set(false);
                queried.clear();
                assertNull(hud.preview(player, 13));
                assertNull(hud.preview(player, 13));
                assertEquals(List.of(bread), queried);
                offhand.set(true);
                when(player.getMainHandItem()).thenReturn(new ItemStack(Items.STONE));
                queried.clear();
                assertEquals(new NutritionHudCompat.Preview(3, 1.5F), hud.preview(player, 14));
                assertEquals(List.of(apple), queried);

                // A transient host failure must not repeat within the tick or disable later previews.
                var reads = new AtomicInteger();
                when(player.getMainHandItem()).thenAnswer(call -> {
                    if (reads.incrementAndGet() == 1) throw new IllegalStateException("test transient hand read");
                    return apple;
                });
                assertNull(hud.preview(player, 15));
                assertNull(hud.preview(player, 15));
                assertEquals(1, reads.get());
                assertEquals(new NutritionHudCompat.Preview(3, 1.5F), hud.preview(player, 16));
                assertEquals(2, reads.get());
            } finally {
                NeoForge.EVENT_BUS.unregister(listener);
                spec.acceptConfig(null);
            }
        }
    }
}
