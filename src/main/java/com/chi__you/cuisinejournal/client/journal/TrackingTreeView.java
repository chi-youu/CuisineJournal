package com.chi__you.cuisinejournal.client.journal;

import com.chi__you.cuisinejournal.client.ClientJournalState;
import com.chi__you.cuisinejournal.network.JournalFeaturePackets.*;
import com.chi__you.cuisinejournal.network.Network;
import com.chi__you.cuisinejournal.network.TrackingTreePackets.*;
import com.chi__you.cuisinejournal.progression.RecipeTracking;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Session-local choices for each pinned dish, shared by the journal and HUD. */
public final class TrackingTreeView {
    private TrackingTreeView() {}

    public record Address(List<Step> parent, ResourceLocation recipe, int slot) {
        public Address { parent = List.copyOf(parent); }
        List<Step> child(ResourceLocation item) {
            var result = new ArrayList<>(parent);
            result.add(new Step(recipe, slot, item));
            return List.copyOf(result);
        }
    }

    public record Row(boolean methodRow, int depth, ResourceLocation item, Slot slot,
                      ResourceLocation selected, int supplied, long needed, boolean expandable,
                      boolean expanded, int index, int total, ResourceLocation dish, Address address) {
        public boolean complete() { return !methodRow && supplied >= needed; }
    }

    private static final Map<ResourceLocation, Branch> branches = new HashMap<>();
    private static Map<ResourceLocation, Integer> inventory = Map.of();
    private static long generation = Long.MIN_VALUE;
    private static int inventoryVersion;
    private static long nextRequest, inventoryReadAt = Long.MIN_VALUE;

    public static void clear() {
        branches.clear();
        inventory = Map.of();
        inventoryReadAt = Long.MIN_VALUE;
        generation = Long.MIN_VALUE;
        nextRequest = 0;
    }

    public static void catalogueChanged() {
        branches.values().forEach(Branch::invalidate);
    }

    public static void sync(Sync features) {
        generation = features.generation();
        Set<ResourceLocation> live = new HashSet<>();
        for (Tracked track : features.tracks()) {
            live.add(track.dish());
            Branch branch = branches.get(track.dish());
            if (branch == null || !branch.track.recipe().equals(track.recipe())) {
                branches.put(track.dish(), new Branch(generation, track));
            } else {
                branch.update(track, generation);
            }
        }
        branches.keySet().retainAll(live);
    }

    public static void accept(Reply reply) {
        Branch branch = branches.get(reply.query().dish());
        if (branch != null) branch.accept(reply);
    }

    private static Tracked sampleTrack;
    private static List<Row> sample = List.of();

    /** The full-screen editor shows both text levels even on a new world with an empty list. */
    public static List<Row> sampleRows(Tracked track) {
        if (track == sampleTrack) return sample;
        var sugar = ResourceLocation.parse("minecraft:sugar");
        var cane = ResourceLocation.parse("minecraft:sugar_cane");
        List<Slot> slots = track.slots().stream()
                .map(slot -> new Slot(slot.items(), slot.tag(), slot.needed(), slot.items().equals(List.of(sugar))))
                .toList();
        var fixture = new Tracked(track.dish(), track.recipe(), track.method(), track.target(), track.output(), slots);
        var branch = new Branch(0, fixture);
        List<Query> requests = new ArrayList<>();
        var empty = Map.<ResourceLocation, Integer>of();
        branch.render(empty, 0, sugar::equals, true, requests::add);
        for (var query : requests) {
            branch.accept(new Reply(query, 1, ResourceLocation.parse("minecraft:sugar_from_sugar_cane"),
                    ResourceLocation.parse("minecraft:crafting"), 1, List.of(new Slot(List.of(cane), null, 1, false))));
        }
        sampleTrack = track;
        sample = branch.render(empty, 1, sugar::equals, false, unused -> {});
        return sample;
    }

    public static List<Row> rows(Tracked track) {
        long now = Util.getMillis();
        var player = Minecraft.getInstance().player;
        int version = player == null ? -1 : player.getInventory().getTimesChanged();
        if (inventoryReadAt == Long.MIN_VALUE || now - inventoryReadAt >= 1000
                || version != inventoryVersion && now - inventoryReadAt >= 50) {
            inventoryVersion = version;
            inventoryReadAt = now;
            var counts = new HashMap<ResourceLocation, Integer>();
            if (player != null) {
                var inv = player.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    var stack = inv.getItem(i);
                    if (!stack.isEmpty()) counts.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount(), Integer::sum);
                }
            }
            if (!inventory.equals(counts)) inventory = counts;
        }
        Branch branch = branches.get(track.dish());
        // The position editor may show a local sample before the player has any pins.
        boolean sample = branch == null || branch.track != track;
        if (sample) branch = new Branch(generation, track);
        boolean allowQuery = !sample && now >= nextRequest;
        return branch.render(inventory, now, id -> ClientJournalState.dish(id) != null, allowQuery, query -> {
            nextRequest = now + 75;
            Network.toServer(query);
        });
    }

    public static void toggle(Row row) {
        Branch branch = branches.get(row.dish());
        if (branch != null && row.expandable() && !row.methodRow()) branch.toggle(row);
    }

    public static void cycleRecipe(Row row, int delta) {
        Branch branch = branches.get(row.dish());
        if (branch != null && row.methodRow() && row.total() > 1) branch.cycle(row, delta);
    }

    public static void selectItem(Row row, ResourceLocation item) {
        Branch branch = branches.get(row.dish());
        if (branch != null && !row.methodRow() && (item == null || row.slot().items().contains(item))) {
            branch.select(row, item);
        }
    }

    private static final class Choice {
        Slot definition;
        ResourceLocation selected;
        Boolean open;
        boolean previewComplete;
        int index;
        Query pending;
        long sent;
        Reply reply;
    }

    /** One pinned root owns all choices, including different occurrences of the same item. */
    static final class Branch {
        private Tracked track;
        private long generation;
        private final Map<Address, Choice> choices = new HashMap<>();
        private Map<ResourceLocation, Integer> previousInventory;
        private long refreshAt;
        private List<Row> cached = List.of();

        Branch(long generation, Tracked track) {
            this.track = track;
            this.generation = generation;
        }

        void update(Tracked updated, long newGeneration) {
            track = updated;
            if (generation != newGeneration) {
                generation = newGeneration;
                // Visibility or data packs changed: verify each recipe against the new view.
                for (var state : choices.values()) {
                    state.pending = null;
                    state.reply = null;
                }
            }
            invalidate();
        }

        void invalidate() { previousInventory = null; }

        private Choice choice(Row row) { return choices.get(row.address()); }

        void toggle(Row row) {
            var state = choice(row);
            if (state == null) return;
            if (row.complete()) {
                state.previewComplete = !row.expanded();
                if (state.previewComplete) state.open = true;
            } else {
                state.open = !row.expanded();
            }
            invalidate();
        }

        void cycle(Row row, int delta) {
            var state = choice(row);
            if (state == null || row.total() <= 1) return;
            state.index = Math.floorMod(row.index() + delta, row.total());
            state.pending = null;
            state.reply = null;
            invalidate();
        }

        void select(Row row, ResourceLocation item) {
            if (Objects.equals(row.selected(), item)) return;
            var state = new Choice();
            state.definition = row.slot();
            state.selected = item;
            choices.put(row.address(), state);
            invalidate();
        }

        void accept(Reply reply) {
            Query query = reply.query();
            if (query.generation() != generation || !track.dish().equals(query.dish()) || query.path().isEmpty()) return;
            var path = query.path();
            Step last = path.get(path.size() - 1);
            var state = choices.get(new Address(path.subList(0, path.size() - 1), last.recipe(), last.slot()));
            if (state == null || !query.equals(state.pending)) return;
            state.pending = null;
            if (reply.total() == 0 && state.index != 0) {
                // A reload may have removed the previously selected alternative.
                state.index = 0;
                state.reply = null;
            } else {
                state.reply = reply;
            }
            invalidate();
        }

        List<Row> render(Map<ResourceLocation, Integer> inventory, long now, Predicate<ResourceLocation> isDish,
                         boolean allowQuery, Consumer<Query> send) {
            if (previousInventory == inventory && now < refreshAt) return cached;
            var pass = new Pass(now, isDish, allowQuery, send, inventory);
            pass.append(List.of(), track.recipe(), track.slots(), 1);
            cached = List.copyOf(pass.rows);
            previousInventory = inventory;
            refreshAt = pass.refreshAt;
            return cached;
        }

        private final class Pass {
            final long now;
            final Predicate<ResourceLocation> isDish;
            final Consumer<Query> send;
            final Map<ResourceLocation,Integer> inventory, remaining;
            final List<Row> rows = new ArrayList<>();
            boolean allowQuery;
            long refreshAt = Long.MAX_VALUE;

            Pass(long now, Predicate<ResourceLocation> isDish, boolean allowQuery, Consumer<Query> send,
                 Map<ResourceLocation,Integer> inventory) {
                this.now = now;
                this.isDish = isDish;
                this.allowQuery = allowQuery;
                this.send = send;
                this.inventory = inventory;
                this.remaining = new HashMap<>(inventory);
            }

            void append(List<Step> parent, ResourceLocation recipe, List<Slot> slots, long batches) {
                // Reserve the parent's own materials first. A unit already reserved here cannot
                // also be spent on crafting a missing sibling further down the tree.
                List<Choice> states = new ArrayList<>(slots.size());
                List<RecipeTracking.Need> needs = new ArrayList<>(slots.size());
                for (int i = 0; i < slots.size(); i++) {
                    var slot = slots.get(i);
                    var key = new Address(parent, recipe, i);
                    var state = choices.get(key);
                    if (state == null || !sameMaterial(state.definition, slot)) {
                        state = new Choice();
                        choices.put(key, state);
                    }
                    state.definition = slot;
                    states.add(state);
                    if (batches > 0) {
                        var alternatives = state.selected == null ? slot.items() : List.of(state.selected);
                        needs.add(new RecipeTracking.Need(alternatives, (int) Math.min(Integer.MAX_VALUE, batches * slot.needed())));
                    }
                }
                int[] supplied = needs.isEmpty() ? new int[slots.size()] : RecipeTracking.allocateAndConsume(needs, remaining);
                for (int i = 0; i < slots.size(); i++) {
                    material(new Address(parent, recipe, i), slots.get(i), states.get(i), supplied[i], batches * slots.get(i).needed());
                }
            }

            void material(Address address, Slot slot, Choice state, int supplied, long needed) {
                int depth = address.parent().size();
                ResourceLocation specific = state.selected;
                if (specific == null && slot.tag() == null && slot.items().size() == 1) specific = slot.items().get(0);
                ResourceLocation icon = specific == null ? slot.items().stream()
                        .filter(id -> inventory.getOrDefault(id, 0) > 0).findFirst().orElse(slot.items().get(0)) : specific;
                boolean expandable = specific != null && depth < 5 && (slot.expandable() || state.selected != null)
                        && !ancestor(address, specific) && (state.reply == null || state.reply.total() > 0);
                boolean complete = supplied >= needed;
                if (!complete) state.previewComplete = false;
                boolean open = expandable && (complete ? state.previewComplete :
                        state.open != null ? state.open : depth < 2 && isDish.test(specific));
                if (expandable && state.reply == null && (open || state.selected != null)) {
                    request(state, new Query(generation, track.dish(), address.child(specific), state.index));
                }
                rows.add(new Row(false, depth, icon, slot, state.selected, supplied, needed, expandable,
                        open, state.index, 0, track.dish(), address));
                if (!open || state.reply == null) return;
                Reply reply = state.reply;
                rows.add(new Row(true, depth + 1, reply.method(), slot, state.selected, 0, 0, false,
                        true, state.index, reply.total(), track.dish(), address));
                long missing = needed - supplied;
                long batches = missing > 0 ? 1 + (missing - 1) / reply.output() : 0;
                append(reply.query().path(), reply.recipe(), reply.slots(), batches);
            }

            void request(Choice state, Query query) {
                long due = state.pending == null ? now : state.sent + 2500;
                if (allowQuery && now >= due) {
                    state.pending = query;
                    state.sent = now;
                    allowQuery = false;
                    send.accept(query);
                    due = now + 2500;
                }
                refreshAt = Math.min(refreshAt, Math.max(now + 75, due));
            }
        }

        private boolean ancestor(Address address, ResourceLocation item) {
            return track.dish().equals(item) || address.parent().stream().anyMatch(step -> step.item().equals(item));
        }

        private static boolean sameMaterial(Slot first, Slot second) {
            return first == second || first != null && Objects.equals(first.tag(), second.tag())
                    && first.items().equals(second.items());
        }

    }
}
