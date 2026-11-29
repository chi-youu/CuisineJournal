package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Captures the actual inventory even when a multiblock part forwards directly to its controller. */
@Pseudo
@Mixin(targets={
        "vectorwing.farmersdelight.common.block.entity.AbstractStoveBlockEntity",
        "umpaz.nethersdelight.common.block.entity.AbstractStoveBlockEntity",
        "com.renyigesai.immortalers_delight.api.farmersdelight.AbstractStoveBlockEntity"
},remap=false)
public abstract class StoveInputMixin {
    @Inject(method="placeFood",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(Entity actor,ItemStack stack,int time,CallbackInfoReturnable<Boolean> cir) {
        ProductionTracker.beginStoveInput(actor,(BlockEntity)(Object)this);
    }
    @Inject(method="placeFood",at=@At("RETURN"),remap=false)
    private void cuisinejournal$end(Entity actor,ItemStack stack,int time,CallbackInfoReturnable<Boolean> cir) {
        ProductionTracker.endStoveInput(actor);
    }
}
