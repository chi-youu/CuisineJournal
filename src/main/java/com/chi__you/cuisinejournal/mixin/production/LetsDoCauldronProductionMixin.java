package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.satisfy.meadow.core.block.entity.CookingCauldronBlockEntity",remap=false)
public abstract class LetsDoCauldronProductionMixin {
    @Inject(method="finish",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(CallbackInfo ci){ProductionTracker.beginCooking((BlockEntity)(Object)this);}
    @Inject(method="finish",at=@At("RETURN"),remap=false)
    private void cuisinejournal$end(CallbackInfo ci){ProductionTracker.endCooking((BlockEntity)(Object)this);}
    @ModifyArg(method="interact",at=@At(value="INVOKE",target="Lnet/satisfy/meadow/core/block/entity/CookingCauldronBlockEntity;give(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V",ordinal=0),index=1,remap=false)
    private ItemStack cuisinejournal$serve(ItemStack stack){
        ProductionTracker.takeDirect((BlockEntity)(Object)this,stack,4);return stack;
    }
    @ModifyArg(method="interact",at=@At(value="INVOKE",target="Lnet/satisfy/meadow/core/block/entity/CookingCauldronBlockEntity;give(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V",ordinal=1),index=1,remap=false)
    private ItemStack cuisinejournal$serveBulk(ItemStack stack){
        ProductionTracker.takeDirect((BlockEntity)(Object)this,stack,4);return stack;
    }
}
