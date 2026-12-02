package com.chi__you.cuisinejournal.network;

import com.chi__you.cuisinejournal.recipe.TrackingRecipeIndex;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Each request names a path from a pinned dish and asks for exactly one production recipe. */
public final class TrackingTreePackets {
    public static final int MAX_DEPTH = 5;
    private TrackingTreePackets() {}

    public record Step(ResourceLocation recipe, int slot, ResourceLocation item) {
        public Step {
            Objects.requireNonNull(recipe);
            Objects.requireNonNull(item);
            if (slot < 0 || slot >= TrackingRecipeIndex.MAX_SLOTS) throw new IllegalArgumentException("Invalid parent slot");
        }
    }

    public record Query(long generation, ResourceLocation dish, List<Step> path, int index) implements CuisineJournalPacket {
        public static final ResourceLocation ID = ResourceLocation.parse("cuisinejournal:tracking_tree_query");
        public Query {
            Objects.requireNonNull(dish);
            if (path.isEmpty() || path.size() > MAX_DEPTH || index < 0) throw new IllegalArgumentException("Invalid tracking path or index");
            path = List.copyOf(path);
        }
        public ResourceLocation id() { return ID; }
        public void write(FriendlyByteBuf b) {
            b.writeLong(generation);
            b.writeResourceLocation(dish);
            b.writeVarInt(path.size());
            for (var step : path) {
                b.writeResourceLocation(step.recipe());
                b.writeVarInt(step.slot());
                b.writeResourceLocation(step.item());
            }
            b.writeVarInt(index);
        }
        public static Query read(FriendlyByteBuf b) {
            long generation = b.readLong();
            var dish = b.readResourceLocation();
            int count = PacketSafety.count(b, MAX_DEPTH);
            var path = new ArrayList<Step>(count);
            for (int i = 0; i < count; i++)
                path.add(new Step(b.readResourceLocation(), b.readVarInt(), b.readResourceLocation()));
            return new Query(generation, dish, path, b.readVarInt());
        }
    }

    public record Reply(Query query, int total, ResourceLocation recipe, ResourceLocation method, int output,
                        List<JournalFeaturePackets.Slot> slots) implements CuisineJournalPacket {
        public static final ResourceLocation ID = ResourceLocation.parse("cuisinejournal:tracking_tree_reply");
        public Reply {
            Objects.requireNonNull(query);
            if (total < 0 || (total == 0
                    ? recipe != null || method != null || output != 0 || !slots.isEmpty()
                    : query.index() >= total || recipe == null || output < 1 || slots.isEmpty() || slots.size() > TrackingRecipeIndex.MAX_SLOTS))
                throw new IllegalArgumentException("Invalid tracking recipe");
            int ingredients = 0;
            for (var slot : slots) {
                if (slot.needed() < 1 || slot.needed() > TrackingRecipeIndex.MAX_SLOTS - ingredients)
                    throw new IllegalArgumentException("Invalid single-batch count");
                ingredients += slot.needed();
            }
            slots = List.copyOf(slots);
        }
        static Reply empty(Query query) { return new Reply(query, 0, null, null, 0, List.of()); }
        public ResourceLocation id() { return ID; }
        public void write(FriendlyByteBuf b) {
            query.write(b);
            int start = b.writerIndex();
            b.writeVarInt(total);
            if (total == 0) return;
            b.writeResourceLocation(recipe);
            b.writeBoolean(method != null);
            if (method != null) b.writeResourceLocation(method);
            b.writeVarInt(output);
            b.writeVarInt(slots.size());
            for (var slot : slots) {
                if (slot.items().size() > TrackingRecipeIndex.MAX_ALTERNATIVES ||
                        b.writerIndex() - start + TrackingRecipeIndex.slotBytes(slot.items(), slot.tag()) > TrackingRecipeIndex.MAX_RECIPE_BYTES)
                    throw new IllegalArgumentException("Oversized tracking recipe");
                slot.write(b);
            }
        }
        public static Reply read(FriendlyByteBuf b) {
            var query = Query.read(b);
            if (b.readableBytes() > TrackingRecipeIndex.MAX_RECIPE_BYTES) throw new IllegalArgumentException("Oversized tracking recipe");
            int total = b.readVarInt();
            if (total == 0) return empty(query);
            if (total <= query.index()) throw new IllegalArgumentException("Invalid candidate index");
            var recipe = b.readResourceLocation();
            var method = b.readBoolean() ? b.readResourceLocation() : null;
            int output = b.readVarInt();
            int count = PacketSafety.count(b, TrackingRecipeIndex.MAX_SLOTS);
            var slots = new ArrayList<JournalFeaturePackets.Slot>(count);
            for (int i = 0; i < count; i++) slots.add(JournalFeaturePackets.Slot.read(b));
            return new Reply(query, total, recipe, method, output, slots);
        }
    }
}
