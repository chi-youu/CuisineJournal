package com.chi__you.cuisinejournal.network;

import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.culinary.CulinaryProfile;
import com.chi__you.cuisinejournal.culinary.ProfileManager;
import com.chi__you.cuisinejournal.recipe.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

/** Accessed on the server thread. A view contains only roots actually included in the player's sync. */
final class TrackingTreeServer {
    private record View(CulinaryRegistry registry, boolean hide, Set<ResourceLocation> discoveries, long generation,
                        Map<ResourceLocation, TrackingRecipeIndex.Candidate> roots) {}

    private static final Map<CulinaryProfile, View> views = new WeakHashMap<>();
    private static long nextGeneration;
    private TrackingTreeServer() {}

    static long sync(CulinaryProfile profile, Map<ResourceLocation, TrackingRecipeIndex.Candidate> roots) {
        var registry = CulinaryRegistries.current();
        boolean hide = ConfigManager.server().discovery.hideUndiscoveredDetails;
        Set<ResourceLocation> discoveries = Set.of();
        if (hide) {
            var known = new HashSet<ResourceLocation>();
            profile.meals().forEach((id, record) -> { if (record.isDiscovered()) known.add(id); });
            discoveries = Set.copyOf(known);
        }
        var old = views.get(profile);
        long generation = old != null && registry == old.registry() && hide == old.hide() && discoveries.equals(old.discoveries())
                ? old.generation() : ++nextGeneration;
        views.put(profile, new View(registry, hide, discoveries, generation, Map.copyOf(roots)));
        return generation;
    }

    static void send(ServerPlayer player, TrackingTreePackets.Query query) {
        var manager = ProfileManager.get();
        if (manager != null) Network.toPlayer(player, resolve(manager.of(player), query));
    }

    static TrackingTreePackets.Reply resolve(CulinaryProfile profile, TrackingTreePackets.Query query) {
        var registry = CulinaryRegistries.current();
        var view = views.get(profile);
        var pin = profile.recipeTracks().get(query.dish());
        if (view == null || view.registry() != registry || view.generation() != query.generation()
                || view.hide() != ConfigManager.server().discovery.hideUndiscoveredDetails
                || pin == null || !registry.isTracked(query.dish()) || !JournalFeatureHandler.trackingVisible(profile, query.dish()))
            return TrackingTreePackets.Reply.empty(query);

        var parent = view.roots().get(query.dish());
        if (parent == null || !parent.recipe().recipeId().equals(pin.recipe())) return TrackingTreePackets.Reply.empty(query);
        Set<ResourceLocation> ancestors = rootAncestors(query.dish(), parent);
        var index = registry.trackingRecipes();
        for (int depth = 0; depth < query.path().size(); depth++) {
            var step = query.path().get(depth);
            if (!step.recipe().equals(parent.recipe().recipeId()) || step.slot() >= parent.slots().size()
                    || !parent.slots().get(step.slot()).items().contains(step.item()) || !ancestors.add(step.item())
                    || !visible(registry, profile, step.item())) return TrackingTreePackets.Reply.empty(query);
            if (depth + 1 == query.path().size()) {
                var choices = index.choices(step.item());
                if (query.index() >= choices.size()) return TrackingTreePackets.Reply.empty(query);
                var candidate = choices.get(query.index());
                var recipe = candidate.recipe();
                return new TrackingTreePackets.Reply(query, choices.size(), recipe.recipeId(),
                        recipe.method() == null ? null : recipe.method().id(), recipe.outputCount(),
                        slots(profile, candidate, 1, ancestors, depth + 1 < TrackingTreePackets.MAX_DEPTH));
            }
            parent = index.find(step.item(), query.path().get(depth + 1).recipe());
            if (parent == null) return TrackingTreePackets.Reply.empty(query);
        }
        return TrackingTreePackets.Reply.empty(query);
    }

    static Set<ResourceLocation> rootAncestors(ResourceLocation dish, TrackingRecipeIndex.Candidate root) {
        var ancestors = new HashSet<ResourceLocation>();
        ancestors.add(dish);
        ancestors.add(root.recipe().masteryTarget());
        return ancestors;
    }

    private static boolean visible(CulinaryRegistry registry, CulinaryProfile profile, ResourceLocation item) {
        if (HostItemAvailability.hiddenFromCatalogue(item)) return false;
        return !registry.isTracked(item) || JournalFeatureHandler.trackingVisible(profile, DishServingVariants.target(item));
    }

    static List<JournalFeaturePackets.Slot> slots(CulinaryProfile profile, TrackingRecipeIndex.Candidate candidate,
                                                   int batches, Set<ResourceLocation> ancestors, boolean allowChildren) {
        var registry = CulinaryRegistries.current();
        var result = new ArrayList<JournalFeaturePackets.Slot>(candidate.slots().size());
        for (var slot : candidate.slots()) {
            boolean expandable = false;
            if (allowChildren && slot.items().size() == 1 && slot.tag() == null) {
                var item = slot.items().get(0);
                expandable = !ancestors.contains(item) && visible(registry, profile, item)
                        && !registry.trackingRecipes().choices(item).isEmpty();
            }
            result.add(new JournalFeaturePackets.Slot(slot.items(), slot.tag(), slot.count() * batches, expandable));
        }
        return List.copyOf(result);
    }
}
