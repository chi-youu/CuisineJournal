package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.compat.HostReflection;
import com.chi__you.cuisinejournal.tracking.LetsDoFondue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.satisfy.meadow.core.block.FonduePotBlock",remap=false)
public abstract class LetsDoFondueServingMixin {
    @Unique private ItemStack cuisinejournal$portion=ItemStack.EMPTY;
    @Inject(method="useItemOn",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(CallbackInfoReturnable<ItemInteractionResult> cir){cuisinejournal$portion=ItemStack.EMPTY;}
    @Redirect(method="useItemOn",at=@At(value="INVOKE",target="Lnet/satisfy/meadow/core/block/entity/FonduePotBlockEntity;takePortion()Lnet/minecraft/world/item/ItemStack;"),remap=false)
    private ItemStack cuisinejournal$portion(@Coerce Object owner){
        Object raw=HostReflection.invoke(owner,"takePortion");
        cuisinejournal$portion=raw instanceof ItemStack stack?stack:ItemStack.EMPTY;return cuisinejournal$portion;
    }
    @Redirect(method="useItemOn",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"),remap=false)
    private boolean cuisinejournal$serve(net.minecraft.world.entity.player.Inventory inventory,ItemStack result,ItemStack bread,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        var portion=cuisinejournal$portion;cuisinejournal$portion=ItemStack.EMPTY;
        return inventory.add(LetsDoFondue.completed(level.getBlockEntity(pos),player,bread,portion,result));
    }
}
