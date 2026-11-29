package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
@Pseudo
@Mixin(targets="com.github.L_Ender.cataclysm.blockentities.AltarOfAmethyst_Block_Entity",remap=false)
public abstract class AmethystServingMixin {
    @ModifyArg(method="cookAndOutputItems",at=@At(value="INVOKE",target="Lnet/minecraft/world/Containers;dropItemStack(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V",remap=false),index=4,remap=false)
    private ItemStack cuisinejournal$claim(ItemStack result){ProductionTracker.emitted(result);return result;}
}
