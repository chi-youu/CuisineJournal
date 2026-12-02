package com.chi__you.cuisinejournal.client.journal;

import com.chi__you.cuisinejournal.network.JournalFeaturePackets.*;
import com.chi__you.cuisinejournal.network.TrackingTreePackets.*;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

/** Drives the same branch, reply and inventory transitions used by the page and the in-game HUD. */
public final class TrackingTreeViewTest {
    private static final ResourceLocation PIE = id("pie"), DOUGH = id("dough"), WHEAT = id("wheat"),
            APPLE = id("apple"), PEAR = id("pear"), FRUIT = id("fruit");
    private static final long GENERATION = 8;
    private static int checks;

    public static void main(String[] args) {
        missingAndComplete();
        alternativesAndSharedInputs();
        depthAndCycles();
        reloadAndRetry();
        previewFixture();
        largeBatchCounts();
        System.out.println("TrackingTreeViewTest: " + checks + " checks passed");
    }

    private static void missingAndComplete() {
        var branch = branch(List.of(slot(DOUGH, 7), slot(APPLE, 1)));
        var queries = new ArrayList<Query>();
        var partial = Map.of(DOUGH, 2);
        var rows = render(branch, partial, queries);
        check(rows.get(0).expanded() && !rows.get(1).expanded(), "only cookbook materials initially open");
        var query = queries.remove(0);
        branch.accept(reply(query, 2, 3, slot(WHEAT, 2)));
        rows = render(branch, partial, queries);
        check(rows.size() == 4 && rows.get(1).methodRow() && rows.get(1).total() == 2, "first alternative shown");
        check(rows.get(2).needed() == 4 && rows.get(2).depth() == 1, "five missing at three per batch costs four wheat");
        rows = render(branch, Map.of(DOUGH, 7), queries);
        check(rows.size() == 2 && rows.get(0).complete() && !rows.get(0).expanded(), "complete material collapses in place");
        branch.toggle(rows.get(0));
        rows = render(branch, Map.of(DOUGH, 8), queries);
        check(rows.get(2).complete() && rows.get(2).supplied() == 0 && rows.get(2).needed() == 0, "preview zero of zero");
        rows = render(branch, partial, queries);
        check(rows.get(0).expanded() && rows.get(2).needed() == 4, "missing stock restores expansion");
        branch.cycle(rows.get(1), -1);
        rows = render(branch, partial, queries);
        var second = queries.remove(0);
        check(second.index() == 1 && rows.size() == 2, "wrap selection without displaying stale ingredients");
        branch.accept(reply(query, 2, 9, slot(WHEAT, 12)));
        check(render(branch, partial, queries).size() == 2, "late old alternative ignored");
        branch.accept(reply(second, 2, 5, slot(PEAR, 1)));
        rows = render(branch, partial, queries);
        check(rows.get(2).item().equals(PEAR) && rows.get(2).needed() == 1, "replacement yield and recipe");
        branch.toggle(rows.get(0));
        check(render(branch, partial, queries).size() == 2, "manual close persists while missing");
    }

    private static void alternativesAndSharedInputs() {
        var tagged = new Slot(List.of(APPLE, PEAR), FRUIT, 3, true);
        var branch = branch(List.of(tagged, slot(DOUGH, 1), slot(APPLE, 1)));
        var queries = new ArrayList<Query>();
        var inventory = Map.of(APPLE, 2, PEAR, 2);
        var rows = render(branch, inventory, queries);
        check(rows.get(0).supplied() == 3 && rows.get(2).supplied() == 1 && !rows.get(0).expandable(),
                "any tag optimally reserves alternatives and stays closed");
        var dough = queries.remove(0);
        branch.accept(reply(dough, 1, 1, slot(APPLE, 2)));
        rows = render(branch, inventory, queries);
        check(rows.get(3).supplied() == 0, "subrecipe cannot reuse apples allocated to its parent");
        branch.select(rows.get(0), PEAR);
        rows = render(branch, inventory, queries);
        check(rows.get(0).supplied() == 2 && rows.get(0).selected().equals(PEAR) && rows.get(3).supplied() == 1,
                "specified item only and residual inventory redistributes");
        var pear = queries.remove(0);
        branch.accept(reply(pear, 0, 1));
        rows = render(branch, inventory, queries);
        check(!rows.get(0).expandable(), "specified item without recipe");
        branch.select(rows.get(0), null);
        rows = render(branch, inventory, queries);
        check(rows.get(0).supplied() == 3 && rows.get(0).selected() == null, "back to any");
    }

    private static void depthAndCycles() {
        var branch = branch(List.of(slot(DOUGH, 1)));
        var queries = new ArrayList<Query>();
        var empty = Map.<ResourceLocation,Integer>of();
        for (int depth = 0; depth < 5; depth++) {
            var rows = branch.render(empty, 100, ignored -> true, true, queries::add);
            var last = rows.get(rows.size() - 1);
            check(last.depth() == depth && last.expanded() == (depth < 2), "automatic expansion limited to two levels");
            if (!last.expanded()) {
                branch.toggle(last);
                branch.render(empty, 101, ignored -> true, true, queries::add);
            }
            Query q = queries.remove(0);
            check(q.path().size() == depth + 1, "query carries precise path");
            var stale = new Query(GENERATION - 1, q.dish(), q.path(), q.index());
            branch.accept(reply(stale, 1, 1, slot(PIE, 1)));
            check(branch.render(empty, 102, ignored -> true, true, queries::add).size() == rows.size(), "stale directory ignored");
            branch.accept(reply(q, 1, 1, slot(PIE, 1), slot(id("level" + depth), 1)));
            var next = branch.render(empty, 103, ignored -> true, true, queries::add);
            check(!next.get(next.size() - 2).expandable(), "back edge clipped on this path");
        }
        var rows = branch.render(empty, 104, ignored -> true, true, queries::add);
        check(!rows.get(rows.size() - 1).expandable() && queries.isEmpty(), "manual limit terminates traversal");
    }

    private static void reloadAndRetry() {
        var root = new Tracked(PIE, id("pie_recipe"), id("oven"), 1, 1, List.of(slot(APPLE, 2)));
        var branch = new TrackingTreeView.Branch(GENERATION, root);
        var empty = Map.<ResourceLocation,Integer>of();
        var requests = new ArrayList<Query>();
        var row = render(branch, empty, requests).get(0);
        branch.toggle(row);
        render(branch, empty, requests);
        Query original = requests.remove(0);
        branch.render(empty, 1500, DOUGH::equals, true, requests::add);
        check(requests.isEmpty(), "wait for in-flight reply");
        branch.render(empty, 3000, DOUGH::equals, true, requests::add);
        check(requests.remove(0).equals(original), "bounded retry of missing reply");
        branch.accept(reply(original, 2, 1, slot(PEAR, 1)));
        branch.cycle(render(branch, empty, requests).get(1), 1);
        render(branch, empty, requests);
        Query old = requests.remove(0);
        branch.update(root, GENERATION + 1);
        branch.accept(reply(old, 2, 7, slot(WHEAT, 1)));
        check(render(branch, empty, requests).size() == 1, "old-generation answer ignored on refresh");
        var updated = requests.remove(0);
        check(updated.generation() == GENERATION + 1 && updated.index() == 1, "recheck selected recipe on new directory");
        branch.accept(reply(updated, 0, 0));
        render(branch, empty, requests);
        Query first = requests.remove(0);
        check(first.index() == 0, "removed candidate retries first recipe");
        branch.accept(reply(first, 1, 2, slot(PEAR, 1)));
        check(render(branch, empty, requests).get(2).needed() == 1, "new yield used");
        var changed = new Tracked(PIE, root.recipe(), root.method(), 1, 1, List.of(slot(WHEAT, 1)));
        branch.update(changed, GENERATION + 2);
        check(!render(branch, empty, requests).get(0).expanded(), "changed slot does not inherit the previous material's choices");
    }

    private static void largeBatchCounts() {
        long needed = 4096L * 64;
        var branch = branch(List.of(slot(DOUGH, (int) needed)));
        var requests = new ArrayList<Query>();
        var empty = Map.<ResourceLocation,Integer>of();
        for (int depth = 0; depth < 5; depth++) {
            var rows = branch.render(empty, 100, ignored -> true, true, requests::add);
            var parent = rows.get(rows.size() - 1);
            if (!parent.expanded()) {
                branch.toggle(parent);
                branch.render(empty, 100, ignored -> true, true, requests::add);
            }
            branch.accept(reply(requests.remove(0), 1, 1, slot(id("batch" + depth), 64)));
            needed *= 64;
        }
        var rows = branch.render(empty, 101, ignored -> true, true, requests::add);
        check(rows.get(rows.size() - 1).needed() == needed && needed > Integer.MAX_VALUE,
                "five levels of 64 inputs retain the exact target count");
    }

    private static void previewFixture() {
        var sugar = ResourceLocation.parse("minecraft:sugar");
        var root = new Tracked(PIE, PIE, null, 1, 1, List.of(slot(sugar, 1)));
        var sample = TrackingTreeView.sampleRows(root);
        check(sample.size() == 3 && sample.get(0).expanded() && sample.get(2).depth() == 1,
                "empty editor preview exercises nested style locally");
        check(sample == TrackingTreeView.sampleRows(root), "stable preview rows");
    }

    private static List<TrackingTreeView.Row> render(TrackingTreeView.Branch branch, Map<ResourceLocation,Integer> inventory,
                                                     List<Query> queries) {
        return branch.render(inventory, 100, DOUGH::equals, true, queries::add);
    }

    private static TrackingTreeView.Branch branch(List<Slot> slots) {
        return new TrackingTreeView.Branch(GENERATION, new Tracked(PIE, id("pie_recipe"), id("oven"), 1, 1, slots));
    }

    private static Reply reply(Query query, int total, int output, Slot... slots) {
        if (total == 0) return new Reply(query, 0, null, null, 0, List.of());
        return new Reply(query, total, id("recipe" + query.path().size() + "_" + query.index()),
                id("oven"), output, List.of(slots));
    }

    private static Slot slot(ResourceLocation item, int count) { return new Slot(List.of(item), null, count, true); }
    private static ResourceLocation id(String path) { return ResourceLocation.parse("test:" + path); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
