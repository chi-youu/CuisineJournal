package com.chi__you.cuisinejournal.data;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Copy-on-write custom data; callers never mutate a component's backing tag. */
public final class StackData {
    private StackData() {}

    public static boolean has(ItemStack stack) {
        return stack != null && !stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).isEmpty();
    }

    public static CompoundTag read(ItemStack stack) {
        return has(stack) ? stack.get(DataComponents.CUSTOM_DATA).copyTag() : null;
    }

    public static void replace(ItemStack stack, CompoundTag tag) {
        if (stack == null || stack.isEmpty()) return;
        if (tag == null || tag.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag.copy()));
    }

    public static void edit(ItemStack stack, Consumer<CompoundTag> editor) {
        if (stack == null || stack.isEmpty()) return;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        editor.accept(tag);
        replace(stack, tag);
    }

    public static void put(ItemStack stack, String key, Tag value) {
        edit(stack, tag -> tag.put(key, value.copy()));
    }
    public static void putInt(ItemStack stack, String key, int value) {
        edit(stack, tag -> tag.putInt(key, value));
    }
    public static void putString(ItemStack stack, String key, String value) {
        edit(stack, tag -> tag.putString(key, value));
    }
    public static void putFloat(ItemStack stack, String key, float value) {
        edit(stack, tag -> tag.putFloat(key, value));
    }
    public static void putBoolean(ItemStack stack, String key, boolean value) {
        edit(stack, tag -> tag.putBoolean(key, value));
    }
    public static void putUUID(ItemStack stack, String key, UUID value) {
        edit(stack, tag -> tag.putUUID(key, value));
    }
    public static void remove(ItemStack stack, String key) {
        edit(stack, tag -> tag.remove(key));
    }

    /** Restore stored components, then retain explicitly supplied serving overrides. */
    public static void inherit(ItemStack stored, ItemStack serving) {
        if (stored == null || stored.isEmpty() || serving == null || serving.isEmpty()) return;
        var overrides = serving.getComponentsPatch();
        CompoundTag inherited = read(stored);
        CompoundTag local = read(serving);
        serving.applyComponents(stored.getComponentsPatch());
        serving.applyComponents(overrides);
        if (inherited != null) {
            if (local != null) inherited.merge(local);
            replace(serving, inherited);
        }
    }
}
