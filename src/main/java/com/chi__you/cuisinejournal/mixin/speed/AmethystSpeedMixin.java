package com.chi__you.cuisinejournal.mixin.speed;

import com.chi__you.cuisinejournal.progression.CookingSpeed;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets="com.github.L_Ender.cataclysm.blockentities.AltarOfAmethyst_Block_Entity", remap=false)
public abstract class AmethystSpeedMixin {
    @Redirect(method="cookAndOutputItems", at=@At(value="FIELD", target="Lcom/github/L_Ender/cataclysm/blockentities/AltarOfAmethyst_Block_Entity;cookingTime:I", opcode=181), remap=false)
    private void cuisinejournal$progress(@Coerce Object owner, int value) {
        CookingSpeed.write((BlockEntity)owner, "cookingTime", value, "cookingTimeTotal");
    }
}
