package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.InPlaceProductionTracker;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="dev.xkmc.youkaishomecoming.content.pot.steamer.SteamerBlockEntity",remap=false)
public abstract class YoukaiSteamRemovalMixin {
    // Target baseline: user-selected NeoForge Youkai's Homecoming 4.2.16 port.
    // Pending verification against the user's replacement full-edition host.
    // Claim the actual items before the host removes the last rack.
    @Inject(method="removeRack",at=@At("HEAD"),remap=false)
    private void cuisinejournal$remove(CallbackInfo ci){BlockEntity be=(BlockEntity)(Object)this;if(be.getLevel()!=null&&!be.getLevel().isClientSide)InPlaceProductionTracker.removedRack(be);}
}
