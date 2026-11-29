package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.injection.Coerce;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Pseudo
@Mixin(targets="vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity",remap=false)
public abstract class ProductionPotMixin {
    @WrapMethod(method="processCooking(Lnet/minecraft/world/item/crafting/RecipeHolder;Lvectorwing/farmersdelight/common/block/entity/CookingPotBlockEntity;)Z", remap=false)
    private boolean cuisinejournal$cook(RecipeHolder<?> recipe, @Coerce Object pot, Operation<Boolean> original) {
        try (var scope = ProductionTracker.openPotCooking((BlockEntity)(Object)this)) {
            return original.call(recipe, pot);
        }
    }
    @Inject(method={"moveMealToOutput","useStoredContainersOnMeal"},at=@At("HEAD"),remap=false)
    private void cuisinejournal$transferBegin(CallbackInfo ci){ProductionTracker.beginTransfer((BlockEntity)(Object)this);}
    @Inject(method={"moveMealToOutput","useStoredContainersOnMeal"},at=@At("RETURN"),remap=false)
    private void cuisinejournal$transferEnd(CallbackInfo ci){ProductionTracker.endTransfer((BlockEntity)(Object)this);}
    @Inject(method="useHeldItemOnMeal",at=@At("RETURN"),remap=false)
    private void cuisinejournal$held(ItemStack container,CallbackInfoReturnable<ItemStack> cir){ProductionTracker.heldMeal((BlockEntity)(Object)this,container,cir.getReturnValue());}
    @Inject(method="useHeldItemOnMeal",at=@At("HEAD"),remap=false)
    private void cuisinejournal$heldBegin(ItemStack container,CallbackInfoReturnable<ItemStack> cir){ProductionTracker.beginHeldMeal((BlockEntity)(Object)this,container);}
}
