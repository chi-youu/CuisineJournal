package com.chi__you.cuisinejournal.mixin.food;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="io.github.tt432.kitchenkarrot.item.CocktailItem",remap=false)
public abstract class KarrotLastDrinkMixin {
    @Inject(method="finishUsingItem",at=@At("HEAD"),remap=false)
    private void cuisinejournal$snapshot(ItemStack stack,Level level,LivingEntity user,CallbackInfoReturnable<ItemStack> cir,
            @Share("cuisinejournal$drink") LocalRef<ItemStack> original){original.set(stack.copyWithCount(1));}
    @ModifyArg(method="finishUsingItem",at=@At(value="INVOKE",target="Lio/github/tt432/kitchenkarrot/item/CocktailItem;getCocktail(Lnet/minecraft/world/item/ItemStack;)Lio/github/tt432/kitchenkarrot/cocktail/CocktailProperty;",ordinal=1),index=0,remap=false)
    private ItemStack cuisinejournal$effectSource(ItemStack consumed,@Share("cuisinejournal$drink") LocalRef<ItemStack> original){return original.get();}
}
