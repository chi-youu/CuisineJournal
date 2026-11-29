package com.chi__you.cuisinejournal.mixin.food;

import com.chi__you.cuisinejournal.skills.SaturatedHealingScope;
import com.chi__you.cuisinejournal.skills.VanillaSkillNutrition;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public abstract class SaturatedHealingMixin {
    @ModifyVariable(method="heal(F)V", at=@At("HEAD"), argsOnly=true, ordinal=0)
    private float cuisinejournal$saturatedHealing(float amount) {
        return (Object)this instanceof Player player && SaturatedHealingScope.claim(player)
                ? amount * VanillaSkillNutrition.recovery(player) : amount;
    }
}
