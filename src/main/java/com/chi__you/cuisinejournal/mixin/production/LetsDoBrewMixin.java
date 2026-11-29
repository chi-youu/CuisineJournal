package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Pseudo
@Mixin(targets={"net.satisfy.brewery.core.block.entity.BrewstationBlockEntity"},remap=false)
public abstract class LetsDoBrewMixin {
    @Inject(method="saveAdditional",at=@At("RETURN"),remap=false)
    private void cuisinejournal$saveLedger(net.minecraft.nbt.CompoundTag tag,net.minecraft.core.HolderLookup.Provider registries,CallbackInfo ci){
        var data=((BlockEntity)(Object)this).getPersistentData();
        if(data.contains("cuisinejournal:production",10))tag.put("cuisinejournal:brewing_production",data.getCompound("cuisinejournal:production").copy());
    }
    @Inject(method="loadAdditional",at=@At("RETURN"),remap=false)
    private void cuisinejournal$loadLedger(net.minecraft.nbt.CompoundTag tag,net.minecraft.core.HolderLookup.Provider registries,CallbackInfo ci){
        var data=((BlockEntity)(Object)this).getPersistentData();data.remove("cuisinejournal:production");
        if(tag.contains("cuisinejournal:brewing_production",10))data.put("cuisinejournal:production",tag.getCompound("cuisinejournal:brewing_production").copy());
    }
    @Inject(method="brew",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(CallbackInfo ci){ProductionTracker.beginCooking((BlockEntity)(Object)this);}
    @Inject(method="brew",at=@At("RETURN"),remap=false)
    private void cuisinejournal$end(CallbackInfo ci){ProductionTracker.endCooking((BlockEntity)(Object)this);}
}
