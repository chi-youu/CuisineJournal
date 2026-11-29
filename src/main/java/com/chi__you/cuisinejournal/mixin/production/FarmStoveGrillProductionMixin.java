package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.ManualGrillProduction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.satisfy.farm_and_charm.core.block.entity.StoveBlockEntity",remap=false)
public abstract class FarmStoveGrillProductionMixin {
    @Unique private boolean cuisinejournal$dropping;
    @Inject(method="dropGrillItems",at=@At("HEAD"),remap=false)
    private void cuisinejournal$dropBegin(CallbackInfo ci){cuisinejournal$dropping=true;}
    @Inject(method="dropGrillItems",at=@At("RETURN"),remap=false)
    private void cuisinejournal$dropEnd(CallbackInfo ci){cuisinejournal$dropping=false;}
    @Inject(method="placeOnGrill",at=@At("RETURN"),remap=false)
    private void cuisinejournal$inserted(int slot,ItemStack stack,CallbackInfoReturnable<Boolean> cir){
        if(cir.getReturnValue())ManualGrillProduction.farmStoveInserted((BlockEntity)(Object)this,slot);
    }
    @Inject(method="tickGrill",at=@At("HEAD"),remap=false)
    private void cuisinejournal$wait(CallbackInfo ci){com.chi__you.cuisinejournal.tracking.LetsDoSpeed.stoveGrillWait((BlockEntity)(Object)this);}
    @Redirect(method="tickGrill",at=@At(value="INVOKE",target="Lnet/minecraft/core/NonNullList;set(ILjava/lang/Object;)Ljava/lang/Object;",remap=false),remap=false)
    private Object cuisinejournal$completed(NonNullList<ItemStack> items,int slot,Object value){
        var result=(ItemStack)value;ManualGrillProduction.farmStoveOutput((BlockEntity)(Object)this,items.get(slot),result);
        return items.set(slot,result);
    }
    @Inject(method="takeFromGrill",at=@At("RETURN"),remap=false)
    private void cuisinejournal$returnInput(int slot,CallbackInfoReturnable<ItemStack> cir){ManualGrillProduction.farmStoveReturned((BlockEntity)(Object)this,cir.getReturnValue(),cuisinejournal$dropping);}
}
