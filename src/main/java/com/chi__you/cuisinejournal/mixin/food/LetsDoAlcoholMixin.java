package com.chi__you.cuisinejournal.mixin.food;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.server.level.ServerPlayer;
@Pseudo
@Mixin(targets="net.satisfy.brewery.core.item.DrinkBlockItem",remap=false)
public abstract class LetsDoAlcoholMixin {
    @Inject(method="applyEffects",at=@At("HEAD"),cancellable=true,remap=false)
    private void cuisinejournal$gate(CallbackInfo ci){if(!com.chi__you.cuisinejournal.food.CuisineGameplayRules.nativeEffectsEnabled())ci.cancel();}
}
