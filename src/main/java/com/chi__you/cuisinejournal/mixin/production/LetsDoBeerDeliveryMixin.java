package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets="net.satisfy.brewery.core.block.BrewKettleBlock",remap=false)
public abstract class LetsDoBeerDeliveryMixin {
    @Redirect(method="useItemOn",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;addItem(Lnet/minecraft/world/item/ItemStack;)Z",remap=false),remap=false)
    private boolean cuisinejournal$delivered(Player player,ItemStack result){return ProductionTracker.pickup(player.getInventory(),result);}
}
