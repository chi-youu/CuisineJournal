package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.BambooTrayBlockEntity",remap=false)
public abstract class KaleidoscopeTrayMixin {
    @Inject(method="serverTick",at=@At("HEAD"),remap=false)
    private static void cuisinejournal$begin(Level level,BlockPos pos,BlockState state,@Coerce Object tray,CallbackInfo ci){
        KaleidoscopeProduction.begin((BlockEntity)tray,null);
    }
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="serverTick",at=@At(value="INVOKE",target="Lcom/github/ysbbbbbb/kaleidoscopecookery/crafting/recipe/BambooTrayRecipe;getDuration()I",ordinal=0),remap=false)
    private static int cuisinejournal$wait(int duration,Level level,BlockPos pos,BlockState state,@Coerce Object tray,@com.llamalad7.mixinextras.sugar.Local(index=11) int slot){
        var be=(BlockEntity)tray;var progress=(int[])com.chi__you.cuisinejournal.compat.HostReflection.field(be,"processingProgress");
        progress[slot]=KaleidoscopeSpeed.advanceSlot(be,slot,progress[slot],19,duration,progress.length);
        return duration;
    }
    @Inject(method="serverTick",at=@At("RETURN"),remap=false)
    private static void cuisinejournal$end(Level level,BlockPos pos,BlockState state,@Coerce Object tray,CallbackInfo ci){
        KaleidoscopeProduction.end((BlockEntity)tray);
    }
}
