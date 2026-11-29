package com.chi__you.cuisinejournal.food;

import com.mojang.datafixers.util.Pair;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;

/** Converts absolute saturation in 1.21 food components to the domain coefficient. */
public final class FoodPropertiesAccess {
    private FoodPropertiesAccess() {}

    public static float modifier(FoodProperties food) {
        return food.nutrition() > 0 ? food.saturation() / (food.nutrition() * 2F) : 0F;
    }

    public static List<Pair<MobEffectInstance, Float>> effects(FoodProperties food) {
        return food.effects().stream().map(effect -> Pair.of(effect.effect(), effect.probability())).toList();
    }

    public static FoodProperties nutrition(FoodProperties original, int nutrition, float modifier) {
        return new FoodProperties(nutrition, nutrition * modifier * 2F, original.canAlwaysEat(),
                original.eatSeconds(), original.usingConvertsTo(), original.effects());
    }

    public static FoodProperties withoutEffects(FoodProperties original) {
        return new FoodProperties(original.nutrition(), original.saturation(), original.canAlwaysEat(),
                original.eatSeconds(), original.usingConvertsTo(), List.of());
    }
}
