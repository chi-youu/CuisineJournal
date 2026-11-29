package com.chi__you.cuisinejournal.mixin.speed;
import com.chi__you.cuisinejournal.progression.CookingSpeed;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;
@Pseudo
@Mixin(targets="com.sammy.minersdelight.content.block.copper_pot.CopperPotBlockEntity", remap=false)
public abstract class CopperPotSpeedMixin {
    @org.spongepowered.asm.mixin.Shadow private int cookTime;
    @Redirect(method="processCooking", at=@At(value="FIELD", target="Lcom/sammy/minersdelight/content/block/copper_pot/CopperPotBlockEntity;cookTime:I", opcode=181), remap=false)
    private void cuisinejournal$progress(@Coerce Object owner,int value,net.minecraft.world.item.crafting.RecipeHolder<?> recipe,@Coerce Object cookingPot) {
        var be=(BlockEntity)owner;
        var rule=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()));
        Object total=com.chi__you.cuisinejournal.compat.HostReflection.invoke(recipe.value(),"getCookTime");
        boolean allowed=com.chi__you.cuisinejournal.tracking.ProductionTracker.station(be)!=null
                &&(rule==null||rule.capabilities().contains(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING)
                &&rule.acceptsRecipe(net.minecraft.resources.ResourceLocation.parse("farmersdelight:cooking")));
        cookTime=allowed&&total instanceof Number duration?CookingSpeed.advance(be,"cookTime",cookTime,value,duration.intValue()):value;
    }
}
