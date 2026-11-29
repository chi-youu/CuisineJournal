package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.InPlaceProductionTracker;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

@Pseudo
@Mixin(targets="dev.xkmc.youkaishomecoming.content.pot.steamer.RackItemData", remap=false)
public abstract class YoukaiSteamProductionMixin {
    @WrapMethod(method="tick(Ldev/xkmc/youkaishomecoming/content/pot/steamer/SteamerBlockEntity;Lnet/minecraft/world/level/Level;D)Z", remap=false)
    private boolean cuisinejournal$tick(@Coerce Object owner, Level level, double heat, Operation<Boolean> original) {
        try (var frame = InPlaceProductionTracker.begin(this, (BlockEntity) owner)) {
            return original.call(owner, level, heat);
        }
    }
}
