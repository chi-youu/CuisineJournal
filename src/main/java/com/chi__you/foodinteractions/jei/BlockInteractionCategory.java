package com.chi__you.foodinteractions.jei;

import com.chi__you.foodinteractions.FoodInteractionRecipe;
import com.chi__you.foodinteractions.InteractionDisplay;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Native vanilla-style JEI recipe category for placed-food block interactions. */
public final class BlockInteractionCategory implements IRecipeCategory<FoodInteractionRecipe> {
    public static final RecipeType<FoodInteractionRecipe> TYPE =
            RecipeType.create(InteractionDisplay.NAMESPACE, "block_interaction", FoodInteractionRecipe.class);

    public static final int WIDTH = 152;
    public static final int HEIGHT = 54;

    private static final int LEFT_SLOT_BG_X = 14;
    private static final int LEFT_SLOT_BG_Y = 18;
    private static final int ACTION_X = 58;
    private static final int ACTION_Y = 3;
    private static final int ACTION_SIZE = 16;
    private static final int BLOCK_X = 56;
    private static final int BLOCK_Y = 26;
    private static final int BLOCK_W = 20;
    private static final int BLOCK_H = 20;
    private static final int ARROW_X = 90;
    private static final int ARROW_Y = 20;
    private static final int RIGHT_SLOT_X = 121;
    private static final int RIGHT_SLOT_Y = 19;

    private static final ResourceLocation CATEGORY_ICON =
            ResourceLocation.fromNamespaceAndPath(InteractionDisplay.NAMESPACE, "textures/jei/category_icon.png");

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slotDrawable;
    private final IDrawable arrowDrawable;

    public BlockInteractionCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.drawableBuilder(CATEGORY_ICON, 0, 0, 16, 16).setTextureSize(16, 16).build();
        this.slotDrawable = guiHelper.getSlotDrawable();
        this.arrowDrawable = guiHelper.getRecipeArrow();
    }

    @Override public RecipeType<FoodInteractionRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("food_interaction_recipes.jei.category.block_interaction"); }
    @Override public IDrawable getBackground() { return background; }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return HEIGHT; }
    @Override public IDrawable getIcon() { return icon; }
    @Override public boolean needsRecipeBorder() { return true; }
    @Override public ResourceLocation getRegistryName(FoodInteractionRecipe recipe) { return recipe.displayId(); }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, FoodInteractionRecipe recipe, IFocusGroup focuses) {
        if (!recipe.emptyHand()) {
            builder.addSlot(RecipeIngredientRole.INPUT, LEFT_SLOT_BG_X + 1, LEFT_SLOT_BG_Y + 1)
                    .setStandardSlotBackground()
                    .addIngredients(recipe.handInput());
        }

        Block block = recipe.resolvedBlock();
        BlockState state = recipe.resolvedBlockState();
        Item sourceItem = recipe.resolvedSourceItem();
        if (sourceItem != Items.AIR) {
            IRecipeSlotBuilder blockSlot = builder.addSlot(RecipeIngredientRole.INPUT, BLOCK_X, BLOCK_Y);
            blockSlot.addItemStack(new ItemStack(sourceItem));
            blockSlot.setCustomRenderer(VanillaTypes.ITEM_STACK,
                    new BlockStateRenderer(block, state, recipe.statusHint(), BLOCK_W, BLOCK_H));
        }

        ItemStack out = recipe.outputStack();
        if (!out.isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, RIGHT_SLOT_X, RIGHT_SLOT_Y)
                    .setStandardSlotBackground()
                    .addItemStack(out);
        }
    }

    @Override
    public void draw(FoodInteractionRecipe recipe, IRecipeSlotsView recipeSlotsView,
                     GuiGraphics g, double mouseX, double mouseY) {
        if (recipe.emptyHand()) {
            slotDrawable.draw(g, LEFT_SLOT_BG_X, LEFT_SLOT_BG_Y);
        }

        InteractionDisplay.ActionType action = recipe.actionType();
        g.blit(action.texture(), ACTION_X, ACTION_Y, 0, 0, ACTION_SIZE, ACTION_SIZE, ACTION_SIZE, ACTION_SIZE);

        if (recipe.resolvedSourceItem() == Items.AIR) {
            BlockStateRenderer.renderBlock(g, recipe.resolvedBlockState(), BLOCK_X, BLOCK_Y, BLOCK_W, BLOCK_H);
        }

        arrowDrawable.draw(g, ARROW_X, ARROW_Y);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, FoodInteractionRecipe recipe,
                           IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        if (mouseX >= ACTION_X && mouseX < ACTION_X + ACTION_SIZE
                && mouseY >= ACTION_Y && mouseY < ACTION_Y + ACTION_SIZE) {
            tooltip.add(Component.translatable(recipe.actionType().translationKey()));
            return;
        }
        if (recipe.resolvedSourceItem() == Items.AIR
                && mouseX >= BLOCK_X && mouseX < BLOCK_X + BLOCK_W
                && mouseY >= BLOCK_Y && mouseY < BLOCK_Y + BLOCK_H) {
            tooltip.addAll(BlockStateRenderer.buildTooltip(recipe.resolvedBlock(), recipe.statusHint()));
        }
    }
}
