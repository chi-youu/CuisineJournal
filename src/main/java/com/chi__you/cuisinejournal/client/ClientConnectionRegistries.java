package com.chi__you.cuisinejournal.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;

/** Client-only world lookup kept outside the loader-neutral payload implementation. */
public final class ClientConnectionRegistries {
    private ClientConnectionRegistries() {}
    public static boolean isClientThread() { return Minecraft.getInstance().isSameThread(); }

    public static RegistryAccess current() {
        var level = Minecraft.getInstance().level;
        if (level == null) throw new IllegalStateException("Cannot send journal request outside a world");
        return level.registryAccess();
    }
}
