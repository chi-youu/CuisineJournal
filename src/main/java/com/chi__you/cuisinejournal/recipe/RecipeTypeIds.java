package com.chi__you.cuisinejournal.recipe;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeType;

/** Reads recipe identities without registering or replacing third-party types. */
public final class RecipeTypeIds {
    private static final Class<?> SIMPLE_TYPE = RecipeType.simple(
            ResourceLocation.parse("cuisinejournal:recipe_type_probe")).getClass();

    private RecipeTypeIds() {}

    public static ResourceLocation resolve(RecipeType<?> type) {
        if (type == null) return null;
        ResourceLocation registered = BuiltInRegistries.RECIPE_TYPE.getKey(type);
        if (registered != null) return registered;
        // The platform's simple implementation stores exactly the supplied ID in toString().
        if (type.getClass() != SIMPLE_TYPE) return null;
        String name = type.toString();
        if (name == null || name.indexOf(':') <= 0 || name.endsWith(":")) return null;
        ResourceLocation candidate = ResourceLocation.tryParse(name);
        if (candidate == null || BuiltInRegistries.RECIPE_TYPE.containsKey(candidate)) return null;
        return candidate;
    }
}
