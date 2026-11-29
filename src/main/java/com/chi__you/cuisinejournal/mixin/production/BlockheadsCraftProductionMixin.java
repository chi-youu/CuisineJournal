package com.chi__you.cuisinejournal.mixin.production;

import com.chi__you.cuisinejournal.tracking.BlockheadsKitchen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="net.blay09.mods.cookingforblockheads.crafting.AbstractKitchenCraftingRecipeHandler",remap=false)
public abstract class BlockheadsCraftProductionMixin {
    @Inject(method="assemble(Lnet/blay09/mods/cookingforblockheads/crafting/CraftingContext;Lnet/minecraft/world/item/crafting/CraftingRecipe;Ljava/util/List;Lnet/minecraft/core/RegistryAccess;)Lnet/minecraft/world/item/ItemStack;",at=@At("HEAD"),remap=false)
    private void cuisinejournal$begin(CallbackInfoReturnable<ItemStack> cir){BlockheadsKitchen.beginCraft(this);}
    @ModifyArg(method="assemble(Lnet/blay09/mods/cookingforblockheads/crafting/CraftingContext;Lnet/minecraft/world/item/crafting/CraftingRecipe;Ljava/util/List;Lnet/minecraft/core/RegistryAccess;)Lnet/minecraft/world/item/ItemStack;",at=@At(value="INVOKE",target="Lnet/blay09/mods/cookingforblockheads/crafting/TransientHeadlessCraftingContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V"),index=1,remap=false)
    private ItemStack cuisinejournal$ingredient(ItemStack input){BlockheadsKitchen.craftingInput(this,input);return input;}
    @Inject(method="assemble(Lnet/blay09/mods/cookingforblockheads/crafting/CraftingContext;Lnet/minecraft/world/item/crafting/CraftingRecipe;Ljava/util/List;Lnet/minecraft/core/RegistryAccess;)Lnet/minecraft/world/item/ItemStack;",at=@At("RETURN"),remap=false)
    private void cuisinejournal$result(@Coerce Object context,CraftingRecipe recipe,java.util.List<?> inputs,RegistryAccess registries,CallbackInfoReturnable<ItemStack> cir){
        BlockheadsKitchen.craftedContext(this,context,cir.getReturnValue());
    }
}
