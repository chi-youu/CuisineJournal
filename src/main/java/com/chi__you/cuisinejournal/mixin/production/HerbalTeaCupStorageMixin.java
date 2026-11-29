package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.PlacedFoodVariants;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The host keeps potion data in its BE; journal storage retains the complete physical serving. */
@Pseudo
@Mixin(targets="net.satisfy.herbalbrews.core.blocks.TeaCupBlock",remap=false)
public abstract class HerbalTeaCupStorageMixin {
    @Inject(method="setPlacedBy",at=@At("RETURN"),remap=false)
    private void cuisinejournal$placed(Level level,BlockPos pos,BlockState state,LivingEntity placer,ItemStack source,CallbackInfo ci){
        if(!level.isClientSide)PlacedFoodVariants.store(level,pos,source);
    }
    @Redirect(method="playerDestroy",at=@At(value="INVOKE",target="Lnet/satisfy/herbalbrews/core/blocks/TeaCupBlock;popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V",remap=false),remap=false)
    private void cuisinejournal$returned(Level callLevel,BlockPos callPos,ItemStack nativeDrop,Level level,Player player,BlockPos pos,BlockState state,BlockEntity be,ItemStack tool){
        for(var stack:PlacedFoodVariants.drops(level,pos,state,List.of(nativeDrop),false))Block.popResource(callLevel,callPos,stack);
    }
    @Inject(method="playerDestroy",at=@At("RETURN"),remap=false)
    private void cuisinejournal$removed(Level level,Player player,BlockPos pos,BlockState state,BlockEntity be,ItemStack tool,CallbackInfo ci){
        if(!level.isClientSide)PlacedFoodVariants.clear(level,pos);
    }
}
