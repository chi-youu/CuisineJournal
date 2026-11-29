package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class ProductionFurnaceMixin {
    @Inject(method="burn",at=@At("HEAD"))
    private static void cuisinejournal$begin(net.minecraft.core.RegistryAccess registries,net.minecraft.world.item.crafting.RecipeHolder<?> recipe,net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> items,int maximum,AbstractFurnaceBlockEntity furnace,CallbackInfoReturnable<Boolean> cir){ProductionTracker.beginCooking(furnace);}
    @Inject(method="burn",at=@At("RETURN"))
    private static void cuisinejournal$end(net.minecraft.core.RegistryAccess registries,net.minecraft.world.item.crafting.RecipeHolder<?> recipe,net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> items,int maximum,AbstractFurnaceBlockEntity furnace,CallbackInfoReturnable<Boolean> cir){ProductionTracker.endCooking(furnace);}
}
