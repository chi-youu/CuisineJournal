package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Pseudo
@Mixin(targets="net.satisfy.vinery.core.block.entity.ApplePressBlockEntity",remap=false)
public abstract class LetsDoApplePressMixin {
    @Inject(method="fits",at=@At("HEAD"),cancellable=true,remap=false)
    private static void cuisinejournal$journalMetadata(net.minecraft.world.item.ItemStack output,net.minecraft.world.item.ItemStack result,CallbackInfoReturnable<Boolean> cir){
        if(!output.isEmpty()&&com.chi__you.cuisinejournal.food.FoodVariantIdentity.sameProduct(output,result,com.chi__you.cuisinejournal.food.FoodVariantIdentity.PRODUCTION_BOOKKEEPING))
            cir.setReturnValue(output.getCount()+result.getCount()<=output.getMaxStackSize());
    }
    @Inject(method={"processMashing","processFermenting"},at=@At("HEAD"),remap=false)
    private static void cuisinejournal$begin(@Coerce Object be,@Coerce Object recipe,CallbackInfo ci){ProductionTracker.beginApplePress((BlockEntity)be,(net.minecraft.world.item.crafting.Recipe<?>)recipe);}
    @Inject(method={"processMashing","processFermenting"},at=@At("RETURN"),remap=false)
    private static void cuisinejournal$end(@Coerce Object be,@Coerce Object recipe,CallbackInfo ci){ProductionTracker.endCooking((BlockEntity)be);}
}
