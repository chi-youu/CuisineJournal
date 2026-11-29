package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.FluidProductionTracker;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="dev.xkmc.youkaishomecoming.content.pot.ferment.FermentationTankBlockEntity",remap=false)
public abstract class YoukaiFluidProductionMixin {
    // Target baseline: user-selected NeoForge Youkai's Homecoming 4.2.16 port.
    // Pending verification against the user's replacement full-edition host.
    // The recipe mutates items and fluid in place; its return value is not the production result.
    @Inject(method="tick",at=@At(value="INVOKE",target="Ldev/xkmc/youkaishomecoming/content/pot/ferment/FermentationRecipe;assemble(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"),remap=false)
    private void cuisinejournal$begin(CallbackInfo ci){FluidProductionTracker.begin((BlockEntity)(Object)this,true);}
    @Inject(method="tick",at=@At(value="INVOKE",target="Ldev/xkmc/youkaishomecoming/content/pot/ferment/FermentationRecipe;assemble(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",shift=At.Shift.AFTER),remap=false)
    private void cuisinejournal$end(CallbackInfo ci){FluidProductionTracker.end((BlockEntity)(Object)this);}
}
