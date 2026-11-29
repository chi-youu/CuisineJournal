package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.KaleidoscopeProduction;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.SteamerBlockEntity",remap=false)
public abstract class KaleidoscopeSteamerProductionMixin {
    @Inject(method="tick",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(CallbackInfo ci){KaleidoscopeProduction.begin((BlockEntity)(Object)this,null);}
    @Inject(method="tick",at=@At("RETURN"),remap=false)
    private void cuisinejournal$end(CallbackInfo ci){KaleidoscopeProduction.end((BlockEntity)(Object)this);}
}
