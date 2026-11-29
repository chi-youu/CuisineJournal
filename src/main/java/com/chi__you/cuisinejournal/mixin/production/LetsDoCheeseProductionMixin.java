package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.satisfy.meadow.core.block.entity.CheeseFormBlockEntity",remap=false)
public abstract class LetsDoCheeseProductionMixin {
    @Inject(method="finish",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(CallbackInfo ci){ProductionTracker.beginCooking((BlockEntity)(Object)this);}
    @Inject(method="finish",at=@At("RETURN"),remap=false)
    private void cuisinejournal$end(CallbackInfo ci){ProductionTracker.endCooking((BlockEntity)(Object)this);}
    @Inject(method="takeResult",at=@At("RETURN"),remap=false)
    private void cuisinejournal$take(CallbackInfoReturnable<NonNullList<ItemStack>> cir){
        for(ItemStack stack:cir.getReturnValue())ProductionTracker.takeDirect((BlockEntity)(Object)this,stack,2);
    }
}
