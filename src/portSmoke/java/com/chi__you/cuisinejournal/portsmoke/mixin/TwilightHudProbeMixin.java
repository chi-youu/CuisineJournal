package com.chi__you.cuisinejournal.portsmoke.mixin;

import com.chi__you.cuisinejournal.portsmoke.TwilightHudProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="xy177.twilightsparksdelight.client.TSDExtraFoodHud",remap=false)
public abstract class TwilightHudProbeMixin {
    @Inject(method="render",at=@At(value="FIELD",target="Lxy177/twilightsparksdelight/TSDConfig;EXTENDED_FOOD_STATS_ENABLED:Lnet/neoforged/neoforge/common/ModConfigSpec$BooleanValue;"),remap=false)
    private static void cuisinejournal$originalEntry(CallbackInfo ci){TwilightHudProbe.originalEntries++;}
}
