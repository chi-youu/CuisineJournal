package com.chi__you.cuisinejournal.portsmoke.mixin;

import com.chi__you.cuisinejournal.portsmoke.SharedHostObserver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.satisfy.meadow.core.block.entity.CheeseFormBlockEntity",remap=false)
public abstract class SharedCheeseMixin {
    @Inject(method="tick",at=@At("HEAD"),remap=false)
    private static void portsmoke$observe(CallbackInfo ci){SharedHostObserver.cheeseTicks++;}
}
