package com.chi__you.cuisinejournal.mixin.food;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.satisfy.herbalbrews.core.items.DrinkBlockItem",remap=false)
public abstract class HerbalLastDrinkMixin {
    @Inject(method="finishUsingItem",at=@At("HEAD"),remap=false)
    private void cuisinejournal$snapshot(ItemStack stack,Level level,LivingEntity user,CallbackInfoReturnable<ItemStack> cir,
            @Share("cuisinejournal$potion") LocalRef<PotionContents> contents){
        contents.set(stack.getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY));
    }
    @Redirect(method="finishUsingItem",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/ItemStack;getOrDefault(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"),remap=false)
    @SuppressWarnings({"rawtypes","unchecked"})
    private Object cuisinejournal$beforeConsumption(ItemStack stack,DataComponentType<?> type,Object fallback,
            @Share("cuisinejournal$potion") LocalRef<PotionContents> contents){
        return type==DataComponents.POTION_CONTENTS?contents.get():stack.getOrDefault((DataComponentType)type,fallback);
    }
}
