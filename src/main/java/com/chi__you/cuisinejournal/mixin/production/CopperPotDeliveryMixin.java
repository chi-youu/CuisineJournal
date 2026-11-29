package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets="com.sammy.minersdelight.content.block.copper_pot.CopperPotBlock",remap=false)
public abstract class CopperPotDeliveryMixin {
    @Redirect(method="useItemOn",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"),remap=false)
    private boolean cuisinejournal$accepted(Inventory inventory,ItemStack serving){
        return ProductionTracker.pickup(inventory,serving);
    }
}
