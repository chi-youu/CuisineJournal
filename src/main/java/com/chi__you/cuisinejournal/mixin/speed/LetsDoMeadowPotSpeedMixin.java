package com.chi__you.cuisinejournal.mixin.speed;
import com.chi__you.cuisinejournal.tracking.LetsDoSpeed;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets="net.satisfy.meadow.core.block.entity.CookingCauldronBlockEntity",remap=false)
public abstract class LetsDoMeadowPotSpeedMixin {
    @Redirect(method="tick",at=@At(value="FIELD",target="Lnet/satisfy/meadow/core/block/entity/CookingCauldronBlockEntity;cookProgress:I",opcode=181),remap=false)
    private static void cuisinejournal$progress(@Coerce Object owner,int value){LetsDoSpeed.cauldronProgress((BlockEntity)owner,value);}
}
