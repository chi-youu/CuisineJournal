package com.chi__you.cuisinejournal.mixin.speed;
import com.chi__you.cuisinejournal.progression.CookingSpeed;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
@Pseudo
@Mixin(targets="net.hecco.bountifulfares.definition.block.entity.GristmillBlockEntity",remap=false)
public abstract class BountifulGristmillSpeedMixin {
    @Shadow private int progress;
    @Shadow private int maxProgress;
    @Redirect(method="increaseCraftingProgress",at=@At(value="FIELD",target="Lnet/hecco/bountifulfares/definition/block/entity/GristmillBlockEntity;progress:I",opcode=181),remap=false)
    private void cuisinejournal$progress(@Coerce Object owner,int value){
        var be=(BlockEntity)owner;
        var rule=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()));
        boolean allowed=com.chi__you.cuisinejournal.tracking.ProductionTracker.station(be)!=null
                &&(rule==null||rule.capabilities().contains(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING)
                &&rule.acceptsRecipe(net.minecraft.resources.ResourceLocation.parse("bountifulfares:milling_recipe")));
        progress=allowed?CookingSpeed.advance(be,"progress",progress,value,maxProgress):value;
    }
}
