package com.chi__you.cuisinejournal.food;

import com.chi__you.cuisinejournal.CuisineJournalServer;
import com.chi__you.cuisinejournal.culinary.MealStamp;
import com.chi__you.cuisinejournal.recipe.FluidRecipeBridge;
import com.chi__you.cuisinejournal.recipe.RecipeClassifier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import com.chi__you.cuisinejournal.data.StackData;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

/** Repair a player's real stacks before insertion or after restoring their inventory. */
public final class LegacyNonFoodStacks {
    private LegacyNonFoodStacks() {}

    // Verified vanilla material pairs in both releases of Kaleidoscope Cookery 1.6.0.
    // Old stacks do not carry a workstation ID. Never infer a producer from stars alone.
    private static final Map<String, Set<String>> MATERIAL_INPUTS = Map.of(
            "raw_iron", Set.of("iron_ore", "deepslate_iron_ore"),
            "raw_copper", Set.of("copper_ore", "deepslate_copper_ore"),
            "raw_gold", Set.of("gold_ore", "deepslate_gold_ore"),
            "coal", Set.of("coal_ore", "deepslate_coal_ore"),
            "smooth_stone", Set.of("cobblestone"),
            "red_dye", Set.of("beetroot"));

    public static boolean clean(Player player, ItemStack stack) {
        if (!(player instanceof ServerPlayer owner) || !ready(owner)) return false;
        return normalize(stack, (output, input) -> !IngredientProvenance.acceptsProcessedOutput(stack)
                && confirmedRecipe(owner.server, output, input));
    }

    public static void onLogin(ServerPlayer player) {
        if (!ready(player)) return;
        var inventory = player.getInventory();
        boolean changed = false;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            changed |= clean(player, inventory.getItem(slot));
        }
        if (changed) {
            inventory.setChanged();
            player.inventoryMenu.broadcastChanges();
        }
    }

    private static boolean ready(ServerPlayer player) {
        return player.server == CuisineJournalServer.server() && player.server.isSameThread()
                && CuisineJournalServer.catalogueReady();
    }

    static boolean normalize(ItemStack stack, BiPredicate<ResourceLocation, ResourceLocation> recipe) {
        if (stack.isEmpty()) return false;
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (!data.contains(MealStamp.ROOT) && !data.contains(CuisineFoodQuality.QUALITY_SAMPLE)) return false;
        CompoundTag tag = data.copyTag();
        if (CuisineFoodQuality.food(stack)) return false;

        ResourceLocation output = BuiltInRegistries.ITEM.getKey(stack.getItem());
        ResourceLocation input = legacyInput(output, tag);
        boolean removeSources = input != null && recipe.test(output, input);
        tag.remove(MealStamp.ROOT);
        tag.remove(CuisineFoodQuality.QUALITY_SAMPLE);
        if (removeSources) tag.remove(IngredientProvenance.KEY);
        StackData.replace(stack, tag);
        return true;
    }

    private static ResourceLocation legacyInput(ResourceLocation output, CompoundTag tag) {
        if (!output.getNamespace().equals("minecraft")) return null;
        var knownInputs = MATERIAL_INPUTS.get(output.getPath());
        if (knownInputs == null || !tag.contains(MealStamp.ROOT, Tag.TAG_COMPOUND)) return null;
        // A sample, a pending batch, or any other local identity is not the ordinary mill output.
        for (String key : tag.getAllKeys()) {
            if (key.startsWith("cuisinejournal:") && !key.equals(MealStamp.ROOT)
                    && !key.equals(IngredientProvenance.KEY)) return null;
        }
        CompoundTag stamp = tag.getCompound(MealStamp.ROOT);
        if (stamp.size() != 2 || !stamp.contains("stars", Tag.TAG_INT) || stamp.getInt("stars") != 2
                || !stamp.contains("starCap", Tag.TAG_INT) || stamp.getInt("starCap") != 5) return null;
        var sources = tag.getList(IngredientProvenance.KEY, Tag.TAG_STRING);
        if (sources.size() != 1) return null;
        String id = sources.getString(0);
        ResourceLocation input = ResourceLocation.tryParse(id);
        return input != null && input.toString().equals(id) && input.getNamespace().equals("minecraft")
                && knownInputs.contains(input.getPath()) ? input : null;
    }

    private static boolean confirmedRecipe(MinecraftServer server, ResourceLocation output, ResourceLocation input) {
        var id = ResourceLocation.parse("kaleidoscope_cookery:millstone/" + output.getPath() + "_from_" + input.getPath());
        var holder = server.getRecipeManager().byKey(id).orElse(null);
        return holder != null && matchesMillstone(holder, server.registryAccess(), output, input);
    }

    static boolean matchesMillstone(RecipeHolder<?> holder, RegistryAccess access, ResourceLocation output, ResourceLocation input) {
        var recipe = holder.value();
        if (!recipe.getClass().getName().equals("com.github.ysbbbbbb.kaleidoscopecookery.crafting.recipe.MillstoneRecipe")) return false;
        var inputs = FluidRecipeBridge.inputs(recipe);
        if (inputs.size() != 1 || !inputs.get(0).test(new ItemStack(BuiltInRegistries.ITEM.get(input)))) return false;
        var results = RecipeClassifier.outputs(holder, access);
        return results.size() == 1 && ItemStack.isSameItemSameComponents(results.get(0), new ItemStack(BuiltInRegistries.ITEM.get(output)));
    }
}
