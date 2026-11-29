package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="com.bmt.kaleidoscope_world_liquor.block.entity.FreezerBlockEntity",remap=false)
public abstract class KaleidoscopeWorldFreezerMixin {
    @ModifyArg(method="insertItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Z",at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/items/ItemStackHandler;setStackInSlot(ILnet/minecraft/world/item/ItemStack;)V"),index=1,remap=false)
    private ItemStack cuisinejournal$lastInput(ItemStack stack){return KaleidoscopeProduction.insertedVariant(stack);}
    @Inject(method="tryStartCrafting",at=@At("HEAD"),remap=false)
    private void cuisinejournal$before(CallbackInfoReturnable<Boolean> cir){KaleidoscopeProduction.begin((BlockEntity)(Object)this,null);}
    @Inject(method="tryStartCrafting",at=@At("RETURN"),remap=false)
    private void cuisinejournal$after(CallbackInfoReturnable<Boolean> cir){KaleidoscopeProduction.endVirtual((BlockEntity)(Object)this,cir.getReturnValue());}
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="extractOutput",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"),remap=false)
    private ItemStack cuisinejournal$result(ItemStack result){
        result.setCount(1);
        KaleidoscopeProduction.output((BlockEntity)(Object)this,result,true);
        KaleidoscopeProduction.prepareTake(result);return result;
    }
    @Redirect(method="extractOutput",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;addItem(Lnet/minecraft/world/item/ItemStack;)Z"),remap=false)
    private boolean cuisinejournal$accepted(net.minecraft.world.entity.player.Player player,ItemStack item){return ProductionTracker.pickup(player.getInventory(),item);}
    @Redirect(method="extractOutput",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;setItemInHand(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"),remap=false)
    private void cuisinejournal$hand(net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand,ItemStack item){
        KaleidoscopeProduction.claim(player,item);player.setItemInHand(hand,item);
    }
}
