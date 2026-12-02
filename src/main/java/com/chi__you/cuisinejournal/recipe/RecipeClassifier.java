package com.chi__you.cuisinejournal.recipe;

import com.chi__you.cuisinejournal.compat.HostReflection;

import com.chi__you.cuisinejournal.CuisineJournalLog;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns an arbitrary {@link Recipe} into a {@link RecipeEntry}, or explains why
 * it is not a dish.
 *
 * <p>Reads nothing but the vanilla {@code Recipe} interface, which is the whole
 * reason an unknown addon's cooking recipe classifies identically to Farmer's
 * Delight's own.</p>
 *
 * <p>Every call into third-party recipe code is guarded: a modded recipe whose
 * {@code getResultItem} or {@code getIngredients} throws is reported as
 * unclassified and skipped, never allowed to abort the reload.</p>
 */
public final class RecipeClassifier {

    private final EligibilityRules rules;
    private final RegistryAccess registryAccess;

    public RecipeClassifier(EligibilityRules rules, RegistryAccess registryAccess) {
        this.rules = rules;
        this.registryAccess = registryAccess;
    }

    /**
     * @param verdict   why the recipe was or was not accepted
     * @param entry     present only when {@code verdict} is
     *                  {@link EligibilityRules.Verdict#ELIGIBLE}
     * @param failed    the recipe threw while being inspected
     */
    public record Classification(EligibilityRules.Verdict verdict, RecipeEntry entry, boolean failed) {

        static Classification rejected(EligibilityRules.Verdict verdict) {
            return new Classification(verdict, null, false);
        }

        static Classification failure() {
            return new Classification(EligibilityRules.Verdict.NOT_FOOD, null, true);
        }

        public boolean isEligible() {
            return entry != null;
        }
    }

    public Classification classify(RecipeHolder<?> recipe) {
        try {
            return classify(recipe, outputs(recipe, registryAccess).stream().findFirst().orElse(ItemStack.EMPTY), false);
        } catch (RuntimeException | LinkageError failure) {
            logFailure(null, failure);
            return Classification.failure();
        }
    }

    /** All declared cutting outputs, including food after a nonfood byproduct. */
    public List<Classification> classifyAll(RecipeHolder<?> recipe) {
        try {
            List<ItemStack> outputs = outputs(recipe, registryAccess);
            return outputs.isEmpty() ? List.of(classify(recipe, ItemStack.EMPTY, false))
                    : outputs.stream().map(output -> classify(recipe, output, false)).toList();
        } catch (RuntimeException | LinkageError failure) {
            logFailure(null, failure);
            return List.of(Classification.failure());
        }
    }

    /** A confirmed portion's whole item may be inedible; all exclusion rules still apply. */
    public Classification classifyPreparation(RecipeHolder<?> recipe) {
        try {
            return classify(recipe, outputs(recipe, registryAccess).stream().findFirst().orElse(ItemStack.EMPTY), true);
        } catch (RuntimeException | LinkageError failure) {
            logFailure(null, failure);
            return Classification.failure();
        }
    }

    public static List<ItemStack> outputs(RecipeHolder<?> recipe, RegistryAccess access) {
        if(DynamicIngredientRecipes.dough(recipe.value())){
            var result=DynamicIngredientRecipes.output(recipe.value());return result.isEmpty()?List.of():List.of(result);
        }
        if(DynamicIngredientRecipes.rawProcessing(recipe.value()))return List.of();
        String host=recipe.value().getClass().getName();
        if(host.equals("com.github.ysbbbbbb.kaleidoscopecookery.crafting.recipe.MillstoneRecipe")){
            var outputs=new ArrayList<ItemStack>();
            if(HostReflection.invoke(recipe.value(),"results") instanceof List<?> results)for(var result:results){
                if(HostReflection.invoke(result,"chance") instanceof Number chance&&chance.doubleValue()>0
                        &&HostReflection.invoke(result,"stack") instanceof ItemStack stack&&!stack.isEmpty())outputs.add(stack.copy());
            }
            return outputs;
        }
        if(host.equals("com.github.ysbbbbbb.kaleidoscopecookery.crafting.recipe.ChoppingBoardRecipe")){
            Object raw=HostReflection.invoke(recipe.value(),"getResults");
            if(raw instanceof List<?> list)return list.stream().filter(ItemStack.class::isInstance).map(ItemStack.class::cast).map(ItemStack::copy).toList();
        }
        if(host.equals("com.chefmooon.ubesdelight.common.crafting.neoforge.BakingMatRecipeImpl")) {
            Object results=HostReflection.invoke(recipe.value(),"getResultList");
            if(results instanceof List<?> list)return list.stream().filter(ItemStack.class::isInstance).map(ItemStack.class::cast)
                    .filter(stack->!stack.isEmpty()).map(ItemStack::copy).toList();
        }
        if(host.equals("net.ribs.vintagedelight.recipe.FermentingRecipe")) {
            List<ItemStack> result=new ArrayList<>();ItemStack main=recipe.value().getResultItem(access);
            if(main!=null&&!main.isEmpty())result.add(main.copy());
            Object extra=HostReflection.invoke(recipe.value(),"getSecondaryResultItem");
            if(extra instanceof ItemStack stack&&!stack.isEmpty())result.add(stack.copy());
            return List.copyOf(result);
        }
        for (Class<?> type = recipe.value().getClass(); type != null; type = type.getSuperclass()) {
            if (!type.getName().equals("vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe")) continue;
            Object raw = HostReflection.invoke(recipe.value(), "getResults");
            if (!(raw instanceof List<?> list)) throw new IllegalStateException("Missing cutting outputs");
            return list.stream().filter(ItemStack.class::isInstance).map(ItemStack.class::cast)
                    .filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
        }
        ItemStack output = recipe.value().getResultItem(access);
        if ((output == null || output.isEmpty()) && com.chi__you.foodinteractions.LycheeDisplayAccess.generated(recipe)) {
            var displays = com.chi__you.foodinteractions.LycheeDisplayAccess.outputs(recipe);
            if (!displays.isEmpty()) output = displays.get(0);
        }
        if (output == null || output.isEmpty()) output = FluidRecipeBridge.output(recipe.value());
        output = FluidRecipeBridge.servingOutput(recipe.value(), output);
        if (com.chi__you.foodinteractions.LycheeDisplayAccess.freezing(recipe) && output != null
                && output.getItem() instanceof net.minecraft.world.item.BlockItem blockItem) {
            var serving = HostReflection.invoke(blockItem.getBlock(),
                    "getServingItem", blockItem.getBlock().defaultBlockState());
            var count = HostReflection.invoke(blockItem.getBlock(), "getMaxServings");
            if (serving instanceof ItemStack stack && count instanceof Integer servings) output = stack.copyWithCount(servings);
        }
        return output == null || output.isEmpty() ? List.of() : List.of(output);
    }

    public static ResourceLocation typeId(net.minecraft.world.item.crafting.Recipe<?> recipe){
        return RecipeTypeIds.resolve(recipe.getType());
    }

    private Classification classify(RecipeHolder<?> recipe, ItemStack output, boolean preparation) {
        ResourceLocation recipeId;
        ResourceLocation recipeTypeId;
        try {
            recipeId = recipe.id();
            recipeTypeId = typeId(recipe.value());
        } catch (RuntimeException | LinkageError failure) {
            logFailure(null, failure);
            return Classification.failure();
        }
        if (recipeTypeId == null) {
            return Classification.rejected(EligibilityRules.Verdict.NOT_FOOD);
        }

        EligibilityRules.Verdict verdict = preparation && !output.isEmpty()
                ? HostItemAvailability.enabled(output.getItem())
                    ? rules.evaluate(recipeId, recipeTypeId, BuiltInRegistries.ITEM.getKey(output.getItem()), true, output::is)
                    : EligibilityRules.Verdict.EXCLUDED
                : rules.evaluate(recipeId, recipeTypeId, output);
        if (verdict != EligibilityRules.Verdict.ELIGIBLE) {
            return Classification.rejected(verdict);
        }

        ResourceLocation target = BuiltInRegistries.ITEM.getKey(output.getItem());
        if (target == null) {
            return Classification.rejected(EligibilityRules.Verdict.NOT_FOOD);
        }

        List<RecipeEntry.IngredientSlot> slots;
        try {
            slots = readIngredients(recipe);
        } catch (RuntimeException | LinkageError failure) {
            logFailure(recipeId, failure);
            // The dish is still real even if its inputs are unreadable, so it
            // keeps its journal page with an empty ingredient list rather than
            // vanishing from the registry.
            slots = List.of();
        }

        if (rules.isUnpacking(recipeTypeId, slots.size(), output.getCount())) {
            return Classification.rejected(EligibilityRules.Verdict.EXCLUDED);
        }

        return new Classification(EligibilityRules.Verdict.ELIGIBLE,
                entry(recipe, recipeId, recipeTypeId, target, output.getCount(), slots), false);
    }

    /** Read the same physical inputs for storage accounting and the material tree, without admitting new dishes. */
    void collectProductions(RecipeHolder<?> recipe,
                            Map<ResourceLocation, List<IngredientStorageCycles.Production>> productions,
                            Set<ResourceLocation> unreadable, List<RecipeEntry> acquisition) {
        boolean generated = com.chi__you.foodinteractions.LycheeDisplayAccess.generated(recipe);
        boolean blockInteraction = generated && !com.chi__you.foodinteractions.LycheeDisplayAccess.freezing(recipe);
        List<ItemStack> results;
        try {
            results = outputs(recipe, registryAccess);
            if (blockInteraction) {
                var displays = com.chi__you.foodinteractions.LycheeDisplayAccess.outputs(recipe);
                if (!displays.isEmpty()) results = displays;
            }
        } catch (RuntimeException | LinkageError failure) {
            logFailure(null, failure);
            return;
        }
        if (results.isEmpty()) return;
        List<RecipeEntry.IngredientSlot> inputs;
        RecipeType<?> type;
        try {
            inputs = readIngredients(recipe);
            type = recipe.value().getType();
        } catch (RuntimeException | LinkageError failure) {
            if (!generated) for (var output : results) unreadable.add(BuiltInRegistries.ITEM.getKey(output.getItem()));
            return;
        }
        if (!generated) for (var output : results) {
            var target = BuiltInRegistries.ITEM.getKey(output.getItem());
            productions.computeIfAbsent(target, unused -> new ArrayList<>()).add(new IngredientStorageCycles.Production(
                    type == RecipeType.CRAFTING, output.getCount(), inputs));
        }
        try {
            var typeId = RecipeTypeIds.resolve(type);
            if (typeId == null) return;
            if (blockInteraction && inputs.size() > 1) {
                // The block predicate consumes any one matching source.
                inputs = List.of(new RecipeEntry.IngredientSlot(inputs.stream().flatMap(slot -> slot.items().stream())
                        .distinct().sorted().toList()));
            }
            for (var output : results) {
                if (output.isEmpty() || !HostItemAvailability.enabled(output.getItem())) continue;
                var target = BuiltInRegistries.ITEM.getKey(output.getItem());
                acquisition.add(entry(recipe, recipe.id(), typeId, target, output.getCount(), inputs));
            }
        } catch (RuntimeException | LinkageError failure) {
            logFailure(null, failure);
        }
    }

    private static RecipeEntry entry(RecipeHolder<?> recipe, ResourceLocation recipeId, ResourceLocation recipeTypeId,
                                     ResourceLocation target, int count, List<RecipeEntry.IngredientSlot> slots) {
        return new RecipeEntry(
                recipeId,
                recipeTypeId,
                com.chi__you.foodinteractions.LycheeDisplayAccess.freezing(recipe)
                        ? CookingMethod.of("trailandtales_delight", "ice_cream") : CookingMethod.fromRecipeType(recipeTypeId),
                target,
                Math.max(1, count),
                slots,
                target.getNamespace());
    }

    static List<RecipeEntry.IngredientSlot> readIngredients(RecipeHolder<?> recipe) {
        List<RecipeEntry.IngredientSlot> slots = new ArrayList<>();
        if(com.chi__you.foodinteractions.LycheeDisplayAccess.generated(recipe)
                && !com.chi__you.foodinteractions.LycheeDisplayAccess.freezing(recipe)) {
            for(ResourceLocation source:com.chi__you.foodinteractions.LycheeDisplayAccess.sourceItems(recipe))
                slots.add(new RecipeEntry.IngredientSlot(List.of(source),List.of(source),List.of()));
            return slots;
        }
        for (Ingredient ingredient : DynamicIngredientRecipes.dough(recipe.value())?DynamicIngredientRecipes.inputs(recipe.value()):FluidRecipeBridge.inputs(recipe.value())) {
            if (ingredient == null || ingredient.isEmpty()) {
                continue;
            }
            Set<ResourceLocation> items = new LinkedHashSet<>();
            for (ItemStack stack : ingredient.getItems()) {
                if (stack.isEmpty()) {
                    continue;
                }
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (id != null) {
                    items.add(id);
                }
            }
            if (!items.isEmpty()) {
                Set<ResourceLocation> explicit = new LinkedHashSet<>();
                Set<ResourceLocation> tags = new LinkedHashSet<>();
                if (!readOrigin(ingredient, explicit, tags)) {
                    // Unreadable custom ingredient: treat every accepted item as named.
                    explicit.clear(); tags.clear(); explicit.addAll(items);
                }
                slots.add(new RecipeEntry.IngredientSlot(List.copyOf(items), List.copyOf(explicit),
                        List.copyOf(tags)));
            }
        }
        return slots;
    }

    /**
     * Recovers how a slot was written — named items and named tags — from the ingredient's
     * own JSON form. Vanilla and Forge's compound ingredients serialize as {@code {"item":…}},
     * {@code {"tag":…}} or arrays of those. Anything else (NBT, difference, modded types)
     * returns {@code false} and the caller falls back to the expanded item list.
     */
    static boolean readOrigin(Ingredient ingredient, Set<ResourceLocation> explicit, Set<ResourceLocation> tags) {
        try {
            return readOrigin(Ingredient.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, ingredient).getOrThrow(), explicit, tags);
        } catch (RuntimeException | LinkageError failure) {
            return false;
        }
    }

    static boolean readOrigin(com.google.gson.JsonElement json, Set<ResourceLocation> explicit,
                              Set<ResourceLocation> tags) {
        if (json == null || json.isJsonNull()) return false;
        if (json.isJsonArray()) {
            boolean any = false;
            for (com.google.gson.JsonElement child : json.getAsJsonArray()) {
                if (!readOrigin(child, explicit, tags)) return false;
                any = true;
            }
            return any;
        }
        if (!json.isJsonObject()) return false;
        com.google.gson.JsonObject object = json.getAsJsonObject();
        if (object.has("type")) return false;
        if (object.has("tag") && object.get("tag").isJsonPrimitive()) {
            ResourceLocation tag = ResourceLocation.tryParse(object.get("tag").getAsString());
            if (tag == null) return false;
            tags.add(tag);
            return true;
        }
        if (object.has("item") && object.get("item").isJsonPrimitive()) {
            ResourceLocation item = ResourceLocation.tryParse(object.get("item").getAsString());
            if (item == null) return false;
            explicit.add(item);
            return true;
        }
        return false;
    }

    private static void logFailure(ResourceLocation recipeId, Throwable failure) {
        CuisineJournalLog.LOGGER.debug(
                "Skipping recipe {} during culinary classification; it threw while being inspected. "
                        + "The recipe itself is unaffected.",
                recipeId == null ? "<unknown>" : recipeId, failure);
    }
}
