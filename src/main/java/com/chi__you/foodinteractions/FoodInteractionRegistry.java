package com.chi__you.foodinteractions;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers the display-only block interaction recipe type and serializer once per runtime. */
public final class FoodInteractionRegistry {
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, InteractionDisplay.NAMESPACE);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, InteractionDisplay.NAMESPACE);

    public static final DeferredHolder<RecipeType<?>, RecipeType<FoodInteractionRecipe>> TYPE =
            RECIPE_TYPES.register("block_interaction", () -> RecipeType.simple(InteractionDisplay.RECIPE_TYPE_ID));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FoodInteractionRecipe>> SERIALIZER =
            RECIPE_SERIALIZERS.register("block_interaction", FoodInteractionRecipe.Serializer::new);

    private static boolean bound;

    private FoodInteractionRegistry() {}

    public static synchronized void register(IEventBus modBus) {
        if (bound || modBus == null) return;
        bound = true;
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
    }

    public static RecipeType<FoodInteractionRecipe> type() {
        return TYPE.get();
    }

    public static RecipeSerializer<FoodInteractionRecipe> serializer() {
        return SERIALIZER.get();
    }
}
