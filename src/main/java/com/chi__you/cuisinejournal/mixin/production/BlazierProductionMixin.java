package com.chi__you.cuisinejournal.mixin.production;
import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import com.chi__you.cuisinejournal.progression.CookingSpeed;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="com.soytutta.mynethersdelight.common.block.entity.BlazierBlockEntity",remap=false)
public abstract class BlazierProductionMixin {
    @Inject(method="cookTick",at=@At("HEAD"),remap=false)
    private static void cuisinejournal$begin(Level level,BlockPos pos,BlockState state,@Coerce Object owner,CallbackInfo ci){
        ProductionTracker.beginBlazier((BlockEntity)owner);
    }
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="cookTick",at=@At(value="INVOKE",target="Lcom/soytutta/mynethersdelight/common/block/entity/BlazierBlockEntity;getRecipeFor(Lnet/minecraft/world/item/crafting/SingleRecipeInput;Lcom/soytutta/mynethersdelight/common/block/BlazierBlock$HeatLevel;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"),remap=false)
    private static java.util.Optional<?> cuisinejournal$wait(java.util.Optional<?> recipe,Level level,BlockPos pos,BlockState state,@Coerce Object owner,@com.llamalad7.mixinextras.sugar.Local(index=7) int slot){
        if(recipe.isEmpty())return recipe;
        var be=(BlockEntity)owner;
        var rule=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if(ProductionTracker.station(be)==null||rule!=null&&(!rule.capabilities().contains(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING)||!rule.acceptsRecipe(ProductionTracker.blazierMethod(be).id())))return recipe;
        // Native cookTick increments this active slot once after the successful recipe lookup.
        var progress=(int[])com.chi__you.cuisinejournal.compat.HostReflection.field(be,"cookingProgress");
        var totals=(int[])com.chi__you.cuisinejournal.compat.HostReflection.field(be,"cookingTime");
        if(totals[slot]<=0||progress[slot]>=totals[slot])return recipe;
        int before=progress[slot],proposed=before+1;
        progress[slot]=(int)Math.min(totals[slot]-1,(long)before+Math.max(0,CookingSpeed.advance(be,"blazier"+slot,before,proposed,totals[slot])-proposed));
        return recipe;
    }
    @ModifyArg(method="cookTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/Containers;dropItemStack(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V",ordinal=1,remap=false),index=4,remap=false)
    private static ItemStack cuisinejournal$output(ItemStack stack,@com.llamalad7.mixinextras.sugar.Local(index=7) int slot){ProductionTracker.emitted(stack,slot);return stack;}
    @Inject(method="cookTick",at=@At("RETURN"),remap=false)
    private static void cuisinejournal$end(Level level,BlockPos pos,BlockState state,@Coerce Object owner,CallbackInfo ci){ProductionTracker.endCooking((BlockEntity)owner);}
}
