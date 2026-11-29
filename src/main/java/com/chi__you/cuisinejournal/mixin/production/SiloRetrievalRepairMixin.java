package com.chi__you.cuisinejournal.mixin.production;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="net.satisfy.farm_and_charm.core.block.SiloBlock",remap=false)
public abstract class SiloRetrievalRepairMixin {
    @ModifyExpressionValue(method="useItemOn",at=@At(value="INVOKE",target="Lnet/satisfy/farm_and_charm/core/block/entity/SiloBlockEntity;tryRemoveItem()Lnet/minecraft/world/item/ItemStack;"),remap=false)
    private ItemStack cuisinejournal$removed(ItemStack removed,@Share("cuisinejournal$removed") LocalRef<ItemStack> result){result.set(removed);return removed;}
    @Redirect(method="useItemOn",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;addItem(Lnet/minecraft/world/item/ItemStack;)Z"),remap=false)
    private boolean cuisinejournal$deliverActual(Player player,ItemStack emptyHand,@Share("cuisinejournal$removed") LocalRef<ItemStack> result){
        ItemStack removed=result.get();
        if(removed==null||removed.isEmpty())return false;
        boolean accepted=player.addItem(removed);
        if(!removed.isEmpty())player.drop(removed,false);
        return accepted;
    }
}
