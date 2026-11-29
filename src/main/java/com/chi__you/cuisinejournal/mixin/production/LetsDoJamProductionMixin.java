package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.satisfy.bakery.core.block.entity.SmallCookingPotBlockEntity",remap=false)
public abstract class LetsDoJamProductionMixin {
    @Inject(method="bottle",at=@At("HEAD"),remap=false)
    private void cuisinejournal$beforeIngredients(CallbackInfoReturnable<ItemStack> cir){
        if(com.chi__you.cuisinejournal.compat.HostReflection.field(this,"consistency")==null
                &&Boolean.TRUE.equals(com.chi__you.cuisinejournal.compat.HostReflection.invoke(this,"canBottle")))
            ProductionTracker.beginCooking((BlockEntity)(Object)this);
    }
    // Native consistency has fixed the real jar count and consumed the ingredients.
    @Inject(method="bottle",at=@At(value="INVOKE",target="Ljava/util/List;clear()V",shift=At.Shift.AFTER),remap=false)
    private void cuisinejournal$afterIngredients(CallbackInfoReturnable<ItemStack> cir){
        ProductionTracker.endCooking((BlockEntity)(Object)this);
    }
    @Inject(method="bottle",at=@At("RETURN"),remap=false)
    private void cuisinejournal$take(CallbackInfoReturnable<ItemStack> cir){
        ProductionTracker.takeDirect((BlockEntity)(Object)this,cir.getReturnValue(),4);
    }
}
