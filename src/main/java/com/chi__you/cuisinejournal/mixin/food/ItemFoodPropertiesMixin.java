package com.chi__you.cuisinejournal.mixin.food;

import com.chi__you.cuisinejournal.food.CuisineNativeFoodEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Item.class)
public abstract class ItemFoodPropertiesMixin {
    /** Implements NeoForge's inherited default, respecting per-stack food components. */
    public FoodProperties getFoodProperties(net.minecraft.world.item.ItemStack stack,
                                           net.minecraft.world.entity.LivingEntity entity) {
        FoodProperties original = stack.get(net.minecraft.core.component.DataComponents.FOOD);
        return com.chi__you.cuisinejournal.food.CuisineGameplayRules.nativeEffectsEnabled()
                ? original : CuisineNativeFoodEffects.filter(stack, original, false);
    }
}
