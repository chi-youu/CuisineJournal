package com.chi__you.cuisinejournal.recipe;

import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Recognize reversible storage separately from cooking and ingredient-journal visibility. */
public final class IngredientStorageCycles {
    public record Production(boolean crafting, int count, List<RecipeEntry.IngredientSlot> inputs) {
        public Production { inputs = List.copyOf(inputs); }
    }
    /** One observed craft consumes one item per occupied slot. */
    public record Route(ResourceLocation input, int inputCount, ResourceLocation output, int outputCount) {}

    private IngredientStorageCycles() {}
    /** A lossless, single-item compression pair is storage, even if the food has other recipes. */
    public static Set<Route> routes(Map<ResourceLocation,List<Production>> recipes) {
        Set<Route> result = new LinkedHashSet<>();
        recipes.forEach((stored, routes) -> {
            for (var packing : routes) {
                if (!packing.crafting() || packing.count() != 1 || packing.inputs().size() < 2) continue;
                var first = packing.inputs().getFirst();
                if (first.items().size() != 1) continue;
                var food = first.items().getFirst();
                if (food.equals(stored) || !packing.inputs().stream().allMatch(slot -> slot.items().equals(List.of(food)))) continue;
                boolean reverse = recipes.getOrDefault(food,List.of()).stream().anyMatch(unpacking -> unpacking.crafting()
                        && unpacking.count() == packing.inputs().size() && unpacking.inputs().size() == 1
                        && unpacking.inputs().getFirst().items().equals(List.of(stored)));
                if (reverse) {
                    int units = packing.inputs().size();
                    result.add(new Route(food, units, stored, 1));
                    result.add(new Route(stored, 1, food, units));
                }
            }
        });
        return Set.copyOf(result);
    }

    /** ID-only catalogue view retained for existing callers. It loses recipe quantities. */
    public static Map<ResourceLocation,ResourceLocation> pairs(Map<ResourceLocation,List<Production>> recipes) {
        Map<ResourceLocation,ResourceLocation> pairs = new HashMap<>();
        for (var route : routes(recipes)) if (route.outputCount() == 1) pairs.put(route.output(), route.input());
        return Map.copyOf(pairs);
    }

    /** Tests item association only. Award decisions need the counted route. */
    public static boolean storage(ResourceLocation output, Set<ResourceLocation> inputs,
                                  Map<ResourceLocation,ResourceLocation> pairs) {
        if (inputs.size() != 1) return false;
        var input = inputs.iterator().next();
        return input.equals(pairs.get(output)) || output.equals(pairs.get(input));
    }
    public static Set<ResourceLocation> hidden(Map<ResourceLocation,List<Production>> recipes,
                                              List<IngredientJournalIndex.Input> uses, Set<ResourceLocation> unreadable) {
        Map<ResourceLocation,Set<ResourceLocation>> dishes = new HashMap<>();
        for (var use : uses) for (var item : use.slot().items())
            dishes.computeIfAbsent(item, unused -> new HashSet<>()).add(use.dish());
        Set<ResourceLocation> result = new HashSet<>();
        for (var entry : recipes.entrySet()) {
            var stored = entry.getKey();
            if (unreadable.contains(stored) || entry.getValue().isEmpty()) continue;
            ResourceLocation food = null;
            boolean packing = true;
            for (var recipe : entry.getValue()) {
                if (!recipe.crafting() || recipe.count() != 1 || recipe.inputs().size() < 2) { packing = false; break; }
                for (var slot : recipe.inputs()) {
                    if (!slot.tags().isEmpty() || slot.explicitItems().size() != 1) { packing = false; break; }
                    var input = slot.explicitItems().get(0);
                    if (food == null) food = input;
                    else if (!food.equals(input)) { packing = false; break; }
                }
                if (!packing) break;
            }
            if (!packing || food == null || stored.equals(food) || !dishes.getOrDefault(stored, Set.of()).equals(Set.of(food))) continue;
            boolean unpacking = recipes.getOrDefault(food, List.of()).stream().anyMatch(recipe -> recipe.crafting()
                    && recipe.count() > 1 && recipe.inputs().stream().anyMatch(slot -> slot.explicitItems().contains(stored))
                    && recipe.inputs().stream().allMatch(slot -> slot.tags().isEmpty() && slot.explicitItems().size() == 1
                        && (slot.explicitItems().get(0).equals(stored) || container(slot.explicitItems().get(0)))));
            if (unpacking) result.add(stored);
        }
        return Set.copyOf(result);
    }
    private static boolean container(ResourceLocation item) {
        return Set.of("minecraft:glass_bottle", "minecraft:bowl", "minecraft:bucket").contains(item.toString());
    }
}
