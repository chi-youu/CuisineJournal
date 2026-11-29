package com.chi__you.cuisinejournal.mixin.speed;

import com.chi__you.cuisinejournal.tracking.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.SteamerBlockEntity",remap=false)
public abstract class KaleidoscopeSteamerSpeedMixin {
    @Inject(method="cookingTick",at=@At("HEAD"),remap=false)
    private void cuisinejournal$before(CallbackInfo ci){KaleidoscopeSpeed.beforeArray((BlockEntity)(Object)this,"cookingProgress");}
    @Inject(method="cookingTick",at=@At("RETURN"),remap=false)
    private void cuisinejournal$progress(CallbackInfo ci){
        KaleidoscopeSpeed.afterTimedArray((BlockEntity)(Object)this,"cookingProgress","cookingTime");
    }
}
