package com.chi__you.foodinteractions;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Reads display outputs and source items from native interaction recipes and optional user Lychee recipes. */
public final class LycheeDisplayAccess {
    private LycheeDisplayAccess() {}

    public static boolean generated(RecipeHolder<?> recipe) {
        return recipe.id().getNamespace().equals(InteractionDisplay.NAMESPACE);
    }

    public static boolean freezing(RecipeHolder<?> recipe) {
        return generated(recipe) && recipe.id().getPath().startsWith("freezing/trailandtales_delight/ice_bucket/");
    }

    public static List<ItemStack> outputs(RecipeHolder<?> recipe) {
        if (recipe.value() instanceof FoodInteractionRecipe nativeRecipe) {
            ItemStack out = nativeRecipe.outputStack();
            return out.isEmpty() ? List.of() : List.of(out);
        }
        List<ItemStack> result = new ArrayList<>();
        try {
            Object raw = recipe.value().getClass().getMethod("foodInteractionOutput").invoke(recipe.value());
            if (raw instanceof ItemStack stack && !stack.isEmpty()) {
                result.add(stack.copy());
                return result;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
        try {
            Object raw = recipe.value().getClass().getMethod("allActions").invoke(recipe.value());
            if (raw instanceof Stream<?> stream) try (stream) {
                for (Object action : stream.toList()) {
                    Object items = action.getClass().getMethod("getOutputItems").invoke(action);
                    if (items instanceof List<?> list) {
                        for (Object item : list) {
                            if (item instanceof ItemStack stack && !stack.isEmpty()) result.add(stack.copy());
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
        return result;
    }

    public static List<ResourceLocation> sourceItems(RecipeHolder<?> recipe) {
        if (!generated(recipe)) return List.of();
        if (recipe.value() instanceof FoodInteractionRecipe nativeRecipe) {
            ResourceLocation source = nativeRecipe.foodInteractionSource();
            return source == null ? List.of() : List.of(source);
        }
        try {
            Object raw = recipe.value().getClass().getMethod("foodInteractionSource").invoke(recipe.value());
            if (raw instanceof ResourceLocation source) return List.of(source);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
        return List.of();
    }
}
