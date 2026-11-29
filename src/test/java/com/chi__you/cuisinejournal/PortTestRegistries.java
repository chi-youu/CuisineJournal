package com.chi__you.cuisinejournal;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;

/** Actual built-in registry view for component and SavedData codec regressions. */
public final class PortTestRegistries {
    private PortTestRegistries() {}
    public static RegistryAccess current() {
        return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }
}
