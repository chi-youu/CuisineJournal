package com.chi__you.cuisinejournal.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** Item components require the connection's registry view, including on local connections. */
public final class PacketStacks {
    private PacketStacks() {}

    private static RegistryFriendlyByteBuf registryBuffer(FriendlyByteBuf buffer) {
        if (buffer instanceof RegistryFriendlyByteBuf registries) return registries;
        throw new IllegalArgumentException("Item payload requires a registry-aware connection buffer");
    }

    public static void write(FriendlyByteBuf buffer, ItemStack stack) {
        ItemStack.OPTIONAL_STREAM_CODEC.encode(registryBuffer(buffer), stack);
    }

    public static ItemStack read(FriendlyByteBuf buffer) {
        return ItemStack.OPTIONAL_STREAM_CODEC.decode(registryBuffer(buffer));
    }
}
