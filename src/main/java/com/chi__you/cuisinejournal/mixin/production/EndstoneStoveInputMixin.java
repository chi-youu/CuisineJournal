package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.axedgaming.endersdelight.block.entity.EndstoneStoveBlockEntity",remap=false)
public abstract class EndstoneStoveInputMixin {
    @Inject(method="addItem",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(CallbackInfoReturnable<Boolean> cir) {
        ProductionTracker.beginStoveInput(ProductionTracker.actor(),(BlockEntity)(Object)this);
    }
    @Inject(method="addItem",at=@At("RETURN"),remap=false)
    private void cuisinejournal$end(CallbackInfoReturnable<Boolean> cir) {
        ProductionTracker.endStoveInput(ProductionTracker.actor());
    }
}
