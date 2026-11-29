package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.ManualGrillProduction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets="net.satisfy.farm_and_charm.core.block.StoveBlock",remap=false)
public abstract class FarmStoveGrillDeliveryMixin {
    @Redirect(method="useGrillSlot",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;addItem(Lnet/minecraft/world/item/ItemStack;)Z",remap=false),remap=false)
    private static boolean cuisinejournal$delivered(Player player,ItemStack result,Level level,BlockPos pos,Player actor,@Coerce Object stove,int slot){
        return ManualGrillProduction.farmStoveDelivered((BlockEntity)stove,player,result);
    }
}
