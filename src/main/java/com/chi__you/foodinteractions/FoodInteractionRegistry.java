package com.chi__you.foodinteractions;

import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registers the display-only block interaction recipe type and serializer once per runtime. */
public final class FoodInteractionRegistry {
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, InteractionDisplay.NAMESPACE);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, InteractionDisplay.NAMESPACE);

    public static final RegistryObject<RecipeType<FoodInteractionRecipe>> TYPE =
            RECIPE_TYPES.register("block_interaction", () -> new RecipeType<>() {
                @Override
                public String toString() {
                    return InteractionDisplay.RECIPE_TYPE_ID.toString();
                }
            });

    public static final RegistryObject<RecipeSerializer<FoodInteractionRecipe>> SERIALIZER =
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
