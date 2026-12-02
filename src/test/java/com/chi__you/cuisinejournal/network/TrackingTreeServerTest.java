package com.chi__you.cuisinejournal.network;

import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.culinary.CulinaryProfile;
import com.chi__you.cuisinejournal.recipe.*;
import io.netty.buffer.Unpooled;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;

import java.util.*;

/** Standalone JavaExec test. Builds the production catalogue from actual shapeless recipes. */
public final class TrackingTreeServerTest {
    private static int checks;
    private static ResourceLocation id(String path) { return ResourceLocation.parse(path.contains(":") ? path : "minecraft:" + path); }
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        checks++;
    }
    private static RecipeHolder<?> craft(String name, Item output, int count, Ingredient... inputs) {
        var slots = NonNullList.of(Ingredient.EMPTY, inputs);
        return new RecipeHolder<>(id(name), new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(output, count), slots));
    }
    private static TrackingTreePackets.Step step(String recipe, int slot, String item) {
        return new TrackingTreePackets.Step(id(recipe), slot, id(item));
    }
    private static TrackingTreePackets.Query query(long generation, int index, TrackingTreePackets.Step... path) {
        return new TrackingTreePackets.Query(generation, id("bread"), List.of(path), index);
    }
    private static void roundTrip(CuisineJournalPacket packet) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            packet.write(buffer);
            check(packet.equals(Network.decode(packet.id(), buffer)) && !buffer.isReadable(), "wire " + packet.id());
        } finally { buffer.release(); }
    }
    private static void reject(Runnable operation) {
        try { operation.run(); }
        catch (IllegalArgumentException expected) { checks++; return; }
        throw new AssertionError("accepted malformed input");
    }
    public static void main(String[] args) throws Exception {
        var noFiles = List.<net.neoforged.fml.loading.moddiscovery.ModFile>of();
        net.neoforged.fml.loading.LoadingModList.of(noFiles, noFiles, List.of(), List.of(), Map.of());
        var mods = net.neoforged.fml.ModList.of(noFiles, List.of());
        var loaded = mods.getClass().getDeclaredMethod("setLoadedMods", List.class);
        loaded.setAccessible(true);
        loaded.invoke(mods, List.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var coal = Ingredient.of(Items.COAL);
        var stick = Ingredient.of(Items.STICK);
        var packedInputs = new Ingredient[9];
        Arrays.fill(packedInputs, coal);
        var recipes = new ArrayList<>(List.of(
                craft("loaf", Items.BREAD, 2, coal, coal, Ingredient.of(Items.FLINT, Items.APPLE)),
                craft("a_unpack", Items.COAL, 9, Ingredient.of(Items.COAL_BLOCK)),
                craft("z_coal", Items.COAL, 2, stick, stick, Ingredient.of(Items.APPLE)),
                craft("a_pack", Items.COAL_BLOCK, 1, packedInputs),
                craft("z_block", Items.COAL_BLOCK, 1, Ingredient.of(Items.FLINT)),
                craft("food_interaction_recipes:freezing/trailandtales_delight/ice_bucket/sample",
                        Items.SNOWBALL, 3, Ingredient.of(Items.ICE)),
                craft("apple_recipe", Items.APPLE, 1, stick),
                craft("stick_recipe", Items.STICK, 1, Ingredient.of(Items.FLINT)),
                craft("flint_recipe", Items.FLINT, 1, Ingredient.of(Items.STRING)),
                craft("string_recipe", Items.STRING, 1, Ingredient.of(Items.PAPER)),
                craft("paper_recipe", Items.PAPER, 1, Ingredient.of(Items.BOOK)),
                craft("book_recipe", Items.BOOK, 1, Ingredient.of(Items.BREAD))));
        var rules = EligibilityRules.DEFAULT;
        var registry = CulinaryRegistry.build(recipes, RegistryAccess.EMPTY, rules, List.of());
        var previous = CulinaryRegistries.current();
        var discovery = ConfigManager.server().discovery;
        boolean oldHide = discovery.hideUndiscoveredDetails;
        try {
            CulinaryRegistries.publish(registry);
            discovery.hideUndiscoveredDetails = false;
            check(registry.isTracked(id("bread")) && !registry.isTracked(id("coal")), "dish boundary");
            var index = registry.trackingRecipes();
            check(index.choices(id("coal_block")).get(1).recipe().recipeId().equals(id("a_pack")), "reversible packing last");
            check(index.find(id("coal"), id("loaf")) == null, "only actual outputs");
            var frozen = index.choices(id("snowball")).get(0);
            check(frozen.recipe().method().id().equals(id("trailandtales_delight:ice_cream"))
                    && frozen.recipe().outputCount() == 3 && frozen.slots().get(0).items().equals(List.of(id("ice"))),
                    "generated freezing acquisition retains its method and actual output");
            var profile = new CulinaryProfile(new UUID(11, 12));
            check(JournalFeatureHandler.updateTracking(profile, new JournalFeaturePackets.Track(id("bread"), id("loaf"), 5))
                    == JournalFeatureHandler.TrackResult.APPLIED, "root accepted");
            var sync = JournalFeatureHandler.snapshot(profile, 1);
            long gen = sync.generation();
            roundTrip(sync);
            var root = sync.tracks().get(0).slots();
            check(root.size() == 2 && root.get(0).needed() == 6 && root.get(0).expandable(), "root merged and scaled");
            check(root.get(1).needed() == 3 && !root.get(1).expandable(), "unselected variants");
            var first = step("loaf", 0, "coal");
            var second = step("z_coal", 0, "stick");
            var named = new RecipeEntry.IngredientSlot(List.of(id("coal")));
            var tag = new RecipeEntry.IngredientSlot(named.items(), List.of(), List.of(id("coals")));
            var fixture = new RecipeEntry(id("tag_recipe"), id("crafting"), CookingMethod.CRAFTING, id("bread"),
                    1, List.of(named, tag, tag), "minecraft");
            var tagged = TrackingTreeServer.slots(profile, TrackingRecipeIndex.root(fixture), 1, Set.of(id("bread")), true);
            check(tagged.size() == 2 && tagged.get(0).expandable() && tagged.get(1).needed() == 2
                    && !tagged.get(1).expandable() && tagged.get(1).tag().equals(id("coals")), "single-member tag is distinct");
            var q = query(gen, 0, first);
            roundTrip(q);
            var reply = TrackingTreeServer.resolve(profile, q);
            roundTrip(reply);
            check(reply.total() == 2 && reply.recipe().equals(id("z_coal")) && reply.output() == 2
                    && reply.method().equals(id("crafting")) && reply.slots().get(0).needed() == 2, "single batch, unpacking last");
            check(TrackingTreeServer.resolve(profile, query(gen, 1, first)).recipe().equals(id("a_unpack")), "candidate paging");
            check(TrackingTreeServer.resolve(profile, query(gen, 0, step("loaf", 1, "apple"))).total() == 1, "selected alternative");
            check(TrackingTreeServer.resolve(profile, query(gen, 0, first, second)).recipe().equals(id("stick_recipe")), "nested parent");
            var path = new TrackingTreePackets.Step[]{first, second, step("stick_recipe", 0, "flint"),
                    step("flint_recipe", 0, "string"), step("string_recipe", 0, "paper")};
            var deepest = TrackingTreeServer.resolve(profile, query(gen, 0, path));
            check(deepest.total() == 1 && !deepest.slots().get(0).expandable(), "five levels stop even when book has a recipe");
            var cycle = TrackingTreeServer.resolve(profile, query(gen, 1, first, step("a_unpack", 0, "coal_block")));
            check(cycle.slots().get(0).items().equals(List.of(id("coal"))) && !cycle.slots().get(0).expandable(), "ancestor flag");
            for (var invalid : List.of(query(gen, 0, first, step("a_unpack", 0, "coal_block"), step("a_pack", 0, "coal")),
                    query(gen, 0, step("z_coal", 0, "coal")), query(gen, 0, step("loaf", 1, "stick")),
                    query(gen, 0, step("loaf", 2, "coal")), query(gen, 0, first, step("loaf", 0, "stick")),
                    query(gen, Integer.MAX_VALUE, first))) {
                var empty = TrackingTreeServer.resolve(profile, invalid);
                check(empty.total() == 0 && empty.recipe() == null && empty.slots().isEmpty(), "invalid path " + invalid);
                roundTrip(empty);
            }
            var stranger = new CulinaryProfile(new UUID(12, 13));
            JournalFeatureHandler.snapshot(stranger, 2);
            check(TrackingTreeServer.resolve(stranger, q).total() == 0, "another player's root is not authority");
            check(gen == JournalFeatureHandler.snapshot(profile, 2).generation(), "unchanged sync stable");
            discovery.hideUndiscoveredDetails = true;
            check(TrackingTreeServer.resolve(profile, q).total() == 0, "visibility switch invalidates before next sync");
            var hidden = JournalFeatureHandler.snapshot(profile, 2);
            check(hidden.generation() != gen && hidden.tracks().isEmpty(), "unknown root hidden");
            profile.meal(id("bread")).discover(2);
            var known = JournalFeatureHandler.snapshot(profile, 2);
            check(!known.tracks().isEmpty() && known.generation() != hidden.generation(), "new discovery changes generation");
            var visible = TrackingTreeServer.resolve(profile, query(known.generation(), 0, first));
            check(visible.total() == 2 && !visible.slots().get(1).expandable(), "nonfood visible, unknown dish remains closed");
            check(TrackingTreeServer.resolve(profile, query(known.generation(), 0, first, step("z_coal", 1, "apple"))).total() == 0,
                    "deep hidden dish cannot be requested");
            profile.trackRecipe(id("bread"), id("foreign"), 1, 1);
            check(TrackingTreeServer.resolve(profile, query(known.generation(), 0, first)).total() == 0, "changed pinned recipe");
            profile.trackRecipe(id("bread"), null, 0, 1);
            check(TrackingTreeServer.resolve(profile, query(known.generation(), 0, first)).total() == 0, "removed root rejected immediately");
            Collections.reverse(recipes);
            var rebuilt = CulinaryRegistry.build(recipes, RegistryAccess.EMPTY, rules, List.of());
            check(rebuilt.trackingRecipes().choices(id("coal")).equals(index.choices(id("coal"))), "reload order stable");
            CulinaryRegistries.publish(rebuilt);
            check(JournalFeatureHandler.snapshot(profile, 2).generation() != known.generation(), "new catalogue changes generation");
            check(PacketSafety.allowed(q.id(), true) && !PacketSafety.allowed(q.id(), false)
                    && PacketSafety.allowed(reply.id(), false) && !PacketSafety.allowed(reply.id(), true), "packet directions");
            reject(() -> query(gen, 0));
            reject(() -> query(gen, -1, first));
            reject(() -> query(gen, 0, first, first, first, first, first, first));
            reject(() -> step("loaf", 64, "coal"));
            reject(() -> new TrackingTreePackets.Reply(q, 1, id("z_coal"), null, 1,
                    List.of(new JournalFeaturePackets.Slot(List.of(id("stick")), null, 65))));
            var bad = new FriendlyByteBuf(Unpooled.buffer());
            try {
                bad.writeLong(gen); bad.writeResourceLocation(id("bread")); bad.writeVarInt(Integer.MAX_VALUE);
                reject(() -> TrackingTreePackets.Query.read(bad));
                bad.clear();
                q.write(bad); bad.writeVarInt(1); bad.writeResourceLocation(id("z_coal")); bad.writeBoolean(false);
                bad.writeVarInt(1); bad.writeVarInt(1); bad.writeVarInt(8193);
                reject(() -> TrackingTreePackets.Reply.read(bad));
                bad.clear();
                var huge = new JournalFeaturePackets.Slot(Collections.nCopies(8192, id("x".repeat(150))), null, 1);
                reject(() -> new TrackingTreePackets.Reply(q, 1, id("large"), null, 1, List.of(huge)).write(bad));
            } finally { bad.release(); }
        } finally {
            discovery.hideUndiscoveredDetails = oldHide;
            CulinaryRegistries.publish(previous);
        }
        System.out.println("TrackingTreeServerTest: " + checks + " checks passed");
    }
}
