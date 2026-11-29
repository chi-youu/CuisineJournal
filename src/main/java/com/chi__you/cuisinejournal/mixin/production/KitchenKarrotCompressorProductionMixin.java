package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="io.github.tt432.kitchenkarrot.blockentity.AirCompressorBlockEntity",remap=false)
public abstract class KitchenKarrotCompressorProductionMixin {
    @ModifyArg(method="finish",at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/items/ItemStackHandler;insertItem(ILnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"),index=1,remap=false)
    private net.minecraft.world.item.ItemStack cuisinejournal$merge(net.minecraft.world.item.ItemStack result){
        var output=com.chi__you.cuisinejournal.tracking.ItemRecipeWorkstations.virtual((net.minecraft.world.level.block.entity.BlockEntity)(Object)this,5);
        return com.chi__you.cuisinejournal.tracking.ItemRecipeWorkstations.nativeMergeOutput(result,output);
    }
    @Inject(method="finish",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(CallbackInfo ci){ProductionTracker.beginCooking((net.minecraft.world.level.block.entity.BlockEntity)(Object)this);}
    @Inject(method="finish",at=@At("RETURN"),remap=false)
    private void cuisinejournal$end(CallbackInfo ci){ProductionTracker.endCooking((net.minecraft.world.level.block.entity.BlockEntity)(Object)this);}
}
