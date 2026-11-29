package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.LetsDoFondue;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.satisfy.meadow.core.block.entity.FonduePotBlockEntity",remap=false)
public abstract class LetsDoFondueInsertionMixin {
    @Inject(method="insert",at=@At("RETURN"),remap=false)
    private void cuisinejournal$inserted(CallbackInfo ci){LetsDoFondue.inserted((BlockEntity)(Object)this);}
}
