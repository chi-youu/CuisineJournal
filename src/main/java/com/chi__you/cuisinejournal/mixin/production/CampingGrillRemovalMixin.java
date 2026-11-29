package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.compat.HostReflection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Camping2.1.6 inherits this removal path without dropping its four physical inputs. */
@Mixin(BlockBehaviour.class)
public abstract class CampingGrillRemovalMixin {
    @Inject(method="onRemove",at=@At("HEAD"))
    private void cuisinejournal$dropInputs(BlockState before,Level level,BlockPos pos,BlockState after,boolean moving,CallbackInfo ci){
        if(level.isClientSide||before.is(after.getBlock())||!before.getBlock().getClass().getName().equals("net.satisfy.camping.core.world.block.GrillBlock"))return;
        Object raw=HostReflection.field(level.getBlockEntity(pos),"items");
        if(!(raw instanceof NonNullList<?> items)||!items.stream().allMatch(ItemStack.class::isInstance))return;
        for(Object value:items)Containers.dropItemStack(level,pos.getX(),pos.getY(),pos.getZ(),(ItemStack)value);
        items.clear();
    }
}
