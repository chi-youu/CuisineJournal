package com.chi__you.cuisinejournal.mixin.client;

import com.chi__you.cuisinejournal.food.CuisineGameplayRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets={"squeek.appleskin.client.HUDOverlayHandler$ExhaustionOverlay",
        "squeek.appleskin.client.HUDOverlayHandler$HungerOverlay",
        "squeek.appleskin.client.HUDOverlayHandler$SaturationOverlay",
        "squeek.appleskin.client.HUDOverlayHandler$HealthOverlay"}, remap=false)
public abstract class AppleSkinNutritionHudMixin {
    @Inject(method="shouldRenderOverlay", at=@At("HEAD"), cancellable=true, remap=false)
    private void cuisinejournal$nutrition(CallbackInfoReturnable<Boolean> cir) {
        if(!CuisineGameplayRules.nutritionDisplayEnabled())cir.setReturnValue(false);
    }
}
