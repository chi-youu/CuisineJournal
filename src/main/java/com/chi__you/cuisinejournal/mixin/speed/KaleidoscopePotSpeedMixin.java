package com.chi__you.cuisinejournal.mixin.speed;

import com.chi__you.cuisinejournal.compat.HostReflection;
import com.chi__you.cuisinejournal.tracking.KaleidoscopeSpeed;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets={"com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.PotBlockEntity",
        "com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.StockpotBlockEntity"},remap=false)
public abstract class KaleidoscopePotSpeedMixin {
    @Unique private int cuisinejournal$before;
    @Unique private int cuisinejournal$status;
    @Inject(method="tick",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(CallbackInfo ci){
        cuisinejournal$before=((Number)HostReflection.field(this,"currentTick")).intValue();
        cuisinejournal$status=((Number)HostReflection.field(this,"status")).intValue();
    }
    @Inject(method="tick",at=@At("RETURN"),remap=false)
    private void cuisinejournal$end(CallbackInfo ci){
        var be=(BlockEntity)(Object)this;int now=((Number)HostReflection.field(this,"currentTick")).intValue();
        int status=((Number)HostReflection.field(this,"status")).intValue();
        boolean stockpot=be.getClass().getSimpleName().equals("StockpotBlockEntity");
        boolean waiting=stockpot?status==2:status==1&&((Number)HostReflection.field(this,"stirFryCount")).intValue()==0;
        if(waiting&&status==cuisinejournal$status&&now>0&&now<cuisinejournal$before){
            KaleidoscopeSpeed.set(be,"currentTick",KaleidoscopeSpeed.remaining(be,now,cuisinejournal$before-now));
            be.getLevel().sendBlockUpdated(be.getBlockPos(),be.getBlockState(),be.getBlockState(),3);
        }
    }
}
