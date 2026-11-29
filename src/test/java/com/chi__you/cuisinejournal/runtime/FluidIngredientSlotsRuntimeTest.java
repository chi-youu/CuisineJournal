package com.chi__you.cuisinejournal.runtime;

import com.chi__you.cuisinejournal.recipe.FluidRecipeBridge;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public final class FluidIngredientSlotsRuntimeTest {
    private static final class NativeSlots implements Recipe<SingleRecipeInput> {
        private final List<Ingredient> input;
        private final NonNullList<Ingredient> declared;
        NativeSlots(List<Ingredient> input,NonNullList<Ingredient> declared){this.input=input;this.declared=declared;}
        public boolean matches(SingleRecipeInput input,Level level){return false;}
        public ItemStack assemble(SingleRecipeInput input,HolderLookup.Provider registries){return ItemStack.EMPTY;}
        public boolean canCraftInDimensions(int width,int height){return true;}
        public ItemStack getResultItem(HolderLookup.Provider registries){return ItemStack.EMPTY;}
        public RecipeSerializer<?> getSerializer(){return RecipeSerializer.SMELTING_RECIPE;}
        public RecipeType<?> getType(){return RecipeType.SMELTING;}
        public NonNullList<Ingredient> getIngredients(){return declared;}
    }
    @Test void repeatedNativeSlotsAreNotDeduplicated(){
        var rice=Ingredient.of(Items.WHEAT);var sugar=Ingredient.of(Items.SUGAR);
        var nativeSlots=List.of(rice,rice,rice,sugar);
        assertEquals(nativeSlots,FluidRecipeBridge.inputs(new NativeSlots(nativeSlots,NonNullList.create())));
        var declared=NonNullList.of(Ingredient.EMPTY,rice,sugar);
        assertEquals(declared,FluidRecipeBridge.inputs(new NativeSlots(nativeSlots,declared)),"authoritative public ingredients are not appended twice");
    }
}
