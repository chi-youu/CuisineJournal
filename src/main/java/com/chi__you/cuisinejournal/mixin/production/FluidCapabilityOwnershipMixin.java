package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.FluidProductionTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockCapability.class)
public abstract class FluidCapabilityOwnershipMixin {
    @Inject(method="getCapability",at=@At("RETURN"))
    private void cuisinejournal$bind(Level level,BlockPos pos,BlockState state,BlockEntity owner,Object context,CallbackInfoReturnable<Object> cir){
        if((Object)this!=Capabilities.FluidHandler.BLOCK||level.isClientSide||cir.getReturnValue()==null)return;
        if(owner==null)owner=level.getBlockEntity(pos);
        FluidProductionTracker.bindTank(owner,cir.getReturnValue());
    }
}
