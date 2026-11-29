package com.chi__you.cuisinejournal.runtime;

public final class EarlyFoodConfigRuntimeTest {
    @org.junit.jupiter.api.Test
    void registrationQueriesAndLoadedConfigLifecycle() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        com.chi__you.cuisinejournal.config.EarlyFoodConfigTest.main(new String[0]);
    }

    @org.junit.jupiter.api.Test
    void actualItemFoodQueryRetainsOriginalEffectsBeforeConfigLoad() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var spec = com.chi__you.cuisinejournal.food.CuisineFoodConfig.SPEC;
        var field = spec.getClass().getDeclaredField("loadedConfig"); field.setAccessible(true);
        var loaded = (net.neoforged.fml.config.IConfigSpec.ILoadedConfig) field.get(spec);
        spec.acceptConfig(null);
        try {
            org.junit.jupiter.api.Assertions.assertFalse(spec.isLoaded());
            var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PUFFERFISH);
            var original = stack.get(net.minecraft.core.component.DataComponents.FOOD);
            org.junit.jupiter.api.Assertions.assertFalse(original.effects().isEmpty());
            org.junit.jupiter.api.Assertions.assertSame(original, stack.getFoodProperties(null));
            org.junit.jupiter.api.Assertions.assertSame(original, stack.getItem().getFoodProperties(stack, null));
        } finally { spec.acceptConfig(loaded); if (loaded != null) spec.afterReload(); }
    }
}
