package com.chi__you.cuisinejournal.recipe;

import net.minecraft.resources.ResourceLocation;

import java.util.*;

/** Acquisition paths keyed by their actual output, independent of dish eligibility and XP. */
public final class TrackingRecipeIndex {
    public static final int MAX_SLOTS = 64;
    public static final int MAX_ALTERNATIVES = 8192;
    // Bounds the work and bytes of one material reply even when many slots have large tags.
    public static final int MAX_RECIPE_BYTES = 1 << 20;

    public record Slot(List<ResourceLocation> items, ResourceLocation tag, int count) {
        public Slot { items = List.copyOf(items); }
    }

    public record Candidate(RecipeEntry recipe, List<Slot> slots) {
        public Candidate { slots = List.copyOf(slots); }
    }

    private record SlotKey(List<ResourceLocation> items, ResourceLocation tag) {}
    private record Choices(List<Candidate> ordered, Map<ResourceLocation, Candidate> byRecipe) {}

    private final Map<ResourceLocation, Choices> byOutput;

    TrackingRecipeIndex(Collection<RecipeEntry> entries, Set<IngredientStorageCycles.Route> storage) {
        Map<ResourceLocation, List<Candidate>> grouped = new HashMap<>();
        for (var entry : entries) {
            var candidate = merge(entry, true);
            if (candidate != null) grouped.computeIfAbsent(entry.masteryTarget(), unused -> new ArrayList<>()).add(candidate);
        }
        var order = Comparator.<Candidate, Boolean>comparing(c -> lowPriority(c.recipe(), storage))
                .thenComparing(c -> c.recipe().recipeId());
        Map<ResourceLocation, Choices> result = new HashMap<>();
        grouped.forEach((item, candidates) -> {
            candidates.sort(order);
            Map<ResourceLocation, Candidate> unique = new LinkedHashMap<>();
            for (var candidate : candidates) unique.putIfAbsent(candidate.recipe().recipeId(), candidate);
            result.put(item, new Choices(List.copyOf(unique.values()), Map.copyOf(unique)));
        });
        byOutput = Map.copyOf(result);
    }

    private static boolean lowPriority(RecipeEntry entry, Set<IngredientStorageCycles.Route> storage) {
        if (!CookingMethod.CRAFTING.equals(entry.method())) return false;
        if (EligibilityRules.DEFAULT.isUnpacking(entry.recipeTypeId(), entry.ingredients().size(), entry.outputCount())) return true;
        var first = entry.ingredients().get(0).items();
        if (first.size() != 1 || !entry.ingredients().stream().allMatch(slot -> slot.items().equals(first))) return false;
        return storage.contains(new IngredientStorageCycles.Route(first.get(0), entry.ingredients().size(),
                entry.masteryTarget(), entry.outputCount()));
    }

    /** Merge in first-occurrence order, preserving the distinction between a named item and a tag. */
    public static Candidate root(RecipeEntry recipe) {
        return merge(recipe, false);
    }

    private static Candidate merge(RecipeEntry recipe, boolean limitReplyBytes) {
        if (recipe.ingredients().isEmpty() || recipe.ingredients().size() > MAX_SLOTS || recipe.outputCount() < 1) return null;
        Map<SlotKey, Integer> counts = new LinkedHashMap<>();
        long bytes = 32L + idBytes(recipe.recipeId()) + (recipe.method() == null ? 0 : idBytes(recipe.method().id()));
        for (var slot : recipe.ingredients()) {
            if (slot.items().isEmpty() || slot.items().size() > MAX_ALTERNATIVES) return null;
            var tag = slot.explicitItems().isEmpty() && slot.tags().size() == 1 ? slot.tags().get(0) : null;
            var key = new SlotKey(slot.items(), tag);
            if (counts.merge(key, 1, Integer::sum) == 1 && limitReplyBytes) {
                bytes += slotBytes(slot.items(), tag);
                if (bytes > MAX_RECIPE_BYTES) return null;
            }
        }
        List<Slot> slots = new ArrayList<>(counts.size());
        counts.forEach((key, count) -> slots.add(new Slot(key.items(), key.tag(), count)));
        return new Candidate(recipe, slots);
    }

    /** Conservative wire budget shared by the reload index and the reply encoder. */
    public static long slotBytes(List<ResourceLocation> items, ResourceLocation tag) {
        long bytes = 12 + (tag == null ? 0 : idBytes(tag));
        for (var item : items) bytes += idBytes(item);
        return bytes;
    }

    // Resource locations contain only ASCII. Five bytes bound their VarInt length prefix.
    private static long idBytes(ResourceLocation id) {
        int length = id.getNamespace().length() + 1 + id.getPath().length();
        return length > 32767 ? MAX_RECIPE_BYTES + 1L : length + 5L;
    }

    public List<Candidate> choices(ResourceLocation output) {
        var choices = byOutput.get(output);
        return choices == null ? List.of() : choices.ordered();
    }

    public Candidate find(ResourceLocation output, ResourceLocation recipe) {
        var choices = byOutput.get(output);
        return choices == null ? null : choices.byRecipe().get(recipe);
    }
}
