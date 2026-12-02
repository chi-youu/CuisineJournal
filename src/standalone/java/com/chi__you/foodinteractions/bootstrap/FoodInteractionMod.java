package com.chi__you.foodinteractions.bootstrap;

import com.chi__you.foodinteractions.FoodInteractionRecipes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod("food_interaction_recipes")
public final class FoodInteractionMod {
    public FoodInteractionMod(IEventBus modBus) {
        FoodInteractionRecipes.register(true, modBus);
    }
}
