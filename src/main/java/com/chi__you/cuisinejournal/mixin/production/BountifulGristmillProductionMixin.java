package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="net.hecco.bountifulfares.definition.block.entity.GristmillBlockEntity",remap=false)
public abstract class BountifulGristmillProductionMixin {
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="craftItem",at=@At(value="INVOKE",target="Lnet/hecco/bountifulfares/definition/recipe/MillingRecipe;getOutput()Lnet/minecraft/world/item/ItemStack;"),remap=false)
    private net.minecraft.world.item.ItemStack cuisinejournal$merge(net.minecraft.world.item.ItemStack result){
        var be=(net.minecraft.world.level.block.entity.BlockEntity)(Object)this;
        return com.chi__you.cuisinejournal.tracking.ItemRecipeWorkstations.nativeMergeOutput(result,((net.minecraft.world.Container)be).getItem(1));
    }
    @Inject(method="tick",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(CallbackInfo ci){ProductionTracker.beginCooking((net.minecraft.world.level.block.entity.BlockEntity)(Object)this);}
    @Inject(method="tick",at=@At("RETURN"),remap=false)
    private void cuisinejournal$end(CallbackInfo ci){ProductionTracker.endCooking((net.minecraft.world.level.block.entity.BlockEntity)(Object)this);}
}
