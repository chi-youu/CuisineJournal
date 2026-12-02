package com.chi__you.foodinteractions.jei;

import com.chi__you.foodinteractions.FoodInteractionRecipe;
import com.chi__you.foodinteractions.FoodInteractionRecipes;
import com.chi__you.foodinteractions.FoodInteractionRegistry;
import com.chi__you.foodinteractions.InteractionDisplay;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

/** Optional JEI integration shared by both Cuisine Journal and the standalone interaction mod. */
@JeiPlugin
public final class FoodInteractionJeiPlugin implements IModPlugin {
    private static final boolean STANDALONE =
            FoodInteractionJeiPlugin.class.getName().contains("foodinteractionsstandalone");
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(
            InteractionDisplay.NAMESPACE, STANDALONE ? "jei" : "jei_embedded");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        if (!FoodInteractionRecipes.isRegistered()) return;
        registration.addRecipeCategories(new BlockInteractionCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (!FoodInteractionRecipes.isRegistered()) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        List<FoodInteractionRecipe> recipes = level.getRecipeManager()
                .getAllRecipesFor(FoodInteractionRegistry.type())
                .stream()
                .map(RecipeHolder::value)
                .toList();
        if (!recipes.isEmpty()) {
            registration.addRecipes(BlockInteractionCategory.TYPE, recipes);
        }
    }
}
