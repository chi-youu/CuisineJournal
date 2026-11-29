package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.KitchenKarrotShaker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets="io.github.tt432.kitchenkarrot.menu.ShakerMenu",remap=false)
public abstract class KitchenKarrotShakerResultMixin {
    @Redirect(method="finishRecipe",at=@At(value="INVOKE",
            target="Lnet/neoforged/neoforge/items/ItemStackHandler;insertItem(ILnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"),remap=false)
    private ItemStack cuisinejournal$result(net.neoforged.neoforge.items.ItemStackHandler handler,int slot,ItemStack raw,boolean simulate,Player user){
        var result=simulate?raw:KitchenKarrotShaker.shakerResult(this,user,handler,raw);
        return handler.insertItem(slot,result,simulate);
    }
}
