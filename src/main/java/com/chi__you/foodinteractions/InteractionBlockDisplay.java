package com.chi__you.foodinteractions;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Map;
import java.util.Optional;

/** Share the same block-to-item identity, state resolution and clean status labels. */
public final class InteractionBlockDisplay {
    private InteractionBlockDisplay() {}

    public static Item sourceItem(Block block) {
        var source = FoodInteractionScanner.source(block);
        return source != null && BuiltInRegistries.ITEM.containsKey(source)
                ? BuiltInRegistries.ITEM.get(source) : block.asItem();
    }

    public static Item sourceItem(ResourceLocation explicitSource, Block block) {
        if (explicitSource != null && BuiltInRegistries.ITEM.containsKey(explicitSource)) {
            Item item = BuiltInRegistries.ITEM.get(explicitSource);
            if (item != Items.AIR) return item;
        }
        return sourceItem(block);
    }

    public static MutableComponent name(Block block) {
        if (Language.getInstance().has(block.getDescriptionId())) return block.getName();
        Item item = sourceItem(block);
        return item == Items.AIR ? block.getName() : new ItemStack(item).getHoverName().copy();
    }

    public static Block resolveBlock(ResourceLocation blockId) {
        return blockId != null && BuiltInRegistries.BLOCK.containsKey(blockId)
                ? BuiltInRegistries.BLOCK.get(blockId) : Blocks.AIR;
    }

    public static BlockState resolveBlockState(ResourceLocation blockId, Map<String, String> stateMap) {
        Block block = resolveBlock(blockId);
        BlockState state = block.defaultBlockState();
        if (stateMap == null || stateMap.isEmpty()) return state;
        var definition = block.getStateDefinition();
        for (var entry : stateMap.entrySet()) {
            Property<?> property = definition.getProperty(entry.getKey());
            if (property != null) {
                state = applyProperty(state, property, entry.getValue());
            }
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState applyProperty(BlockState state, Property<T> property, String rawValue) {
        Optional<T> parsed = property.getValue(rawValue);
        return parsed.map(value -> state.setValue(property, value)).orElse(state);
    }

    public static Component statusComponent(String statusHint) {
        if (statusHint == null || statusHint.isEmpty()) return null;
        if (InteractionDisplay.STATUS_OPEN_LID.equals(statusHint)) {
            return Component.translatable("food_interaction_recipes.jei.status.open_lid").withStyle(ChatFormatting.GRAY);
        }
        if (InteractionDisplay.STATUS_MATURE.equals(statusHint)) {
            return Component.translatable("food_interaction_recipes.jei.status.mature").withStyle(ChatFormatting.GRAY);
        }
        if (statusHint.startsWith(InteractionDisplay.STATUS_SERVINGS_PREFIX)) {
            String count = statusHint.substring(InteractionDisplay.STATUS_SERVINGS_PREFIX.length());
            if (!count.isEmpty()) {
                return Component.translatable("food_interaction_recipes.jei.status.servings", count).withStyle(ChatFormatting.GRAY);
            }
        }
        return null;
    }
}
