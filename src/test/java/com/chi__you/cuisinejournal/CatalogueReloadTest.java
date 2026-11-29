package com.chi__you.cuisinejournal;

import com.chi__you.cuisinejournal.challenge.*;
import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.config.ServerConfig;
import com.chi__you.cuisinejournal.culinary.CulinaryBadge;
import com.chi__you.cuisinejournal.data.*;
import com.chi__you.cuisinejournal.milestone.*;
import com.chi__you.cuisinejournal.network.Packets;
import com.chi__you.cuisinejournal.recipe.*;
import net.minecraft.resources.ResourceLocation;
import java.nio.file.*;
import java.util.*;

public final class CatalogueReloadTest {
    public static void main(String[] args) throws Exception {
        var directory = Files.createTempDirectory("cj-catalogue-reload");
        var document = directory.resolve("cuisinejournal-categories.json");
        var ready = CuisineJournalServer.class.getDeclaredField("catalogueReady");
        ready.setAccessible(true);
        var initialReady = ready.getBoolean(null);
        var initial = new LocalEditSnapshot(directory);
        var originalConfig = ConfigManager.server();
        var publication = preserveDefinitions();
        var previous = definitions("previous");
        var next = definitions("next");
        var older = registry();
        var newer = registry();
        var callbacks = new ArrayList<String>();
        try {
            ready.setBoolean(null, false);
            expectFailure(() -> CuisineJournalServer.commitCatalogue(directory, () -> previous,
                    data -> { throw new IllegalStateException("initial build"); }, data -> callbacks.add("early")));
            check(!CuisineJournalServer.catalogueReady() && callbacks.isEmpty(), "failed first load stays unready");
            CuisineJournalServer.commitCatalogue(directory, () -> previous, data -> older, data -> {}).run();
            var before = ChallengeRegistry.current();
            var milestones = MilestoneTracker.all();
            Files.writeString(document, "previous");
            boolean flavor = ConfigManager.server().flavors.enabled;
            expectFailure(() -> CuisineJournalServer.commitCatalogue(directory, () -> {
                var replacement = new ServerConfig(); replacement.flavors.enabled = !flavor;
                ConfigManager.restoreRuntime(replacement); write(document, "uncommitted"); return next;
            }, data -> {
                check(ChallengeRegistry.current() == before && MilestoneTracker.all() == milestones,
                        "candidates must not replace live references during build");
                throw new NoClassDefFoundError("late recipe dependency");
            }, data -> callbacks.add("early")));
            check(CulinaryRegistries.current() == older && ChallengeRegistry.current() == before
                    && MilestoneTracker.all() == milestones && CulinaryBadge.get(previous.badges().get(0).id()) == previous.badges().get(0),
                    "late failure kept previous registry, challenge, milestone and badge");
            check(CuisineJournalServer.catalogueReady() && callbacks.isEmpty() && ConfigManager.server().flavors.enabled == flavor
                    && Files.readString(document).equals("previous"), "late failure restored runtime and file");
            CatalogueEditCoordinator.apply(directory, () -> write(document, "committed"), () -> {
                Runnable notify = CuisineJournalServer.commitCatalogue(directory, () -> next, data -> newer, data -> {
                    assertPublished(newer, next);
                    CatalogueObservers.run("fixture observer", () -> { callbacks.add("observer"); throw new LinkageError("observer"); });
                    CatalogueObservers.forEach("fixture sync", List.of("first", "second", "third"), player -> {
                        assertPublished(newer, next); callbacks.add(player);
                        if (player.equals("second")) new Packets.SyncCategoryEditor(List.of(), List.of(), Map.of("x".repeat(513), 1L));
                        callbacks.add(player + " sent");
                    });
                    throw new IllegalStateException("observer after player side effects");
                });
                assertPublished(newer, next);
                check(callbacks.isEmpty(), "commit itself must not notify");
                notify.run();
            }, () -> callbacks.add("accepted"));
            check(callbacks.equals(List.of("observer", "first", "first sent", "second", "third", "third sent", "accepted")),
                    "observer/packet construction failure must not skip later recipients or replay prior ones: " + callbacks);
            assertPublished(newer, next);
            check(Files.readString(document).equals("committed"), "outer edit must retain published file");
            System.out.println("CatalogueReloadTest: first-load and late precommit rollback, actual published references, observer and three-player packet-construction failure passed");
        } finally {
            initial.restore(); publication.close(); ConfigManager.restoreRuntime(originalConfig); ready.setBoolean(null, initialReady);
            Files.deleteIfExists(directory);
        }
    }

    static AutoCloseable preserveDefinitions() throws Exception {
        var fields = new LinkedHashMap<java.lang.reflect.Field, Object>();
        for (var entry : Map.of(ChallengeRegistry.class, List.of("current", "rotating"),
                MilestoneTracker.class, List.of("milestones"), CulinaryBadge.class, List.of("definitions"),
                DailyRotation.class, List.of("currentDay", "dailyChallenges"), CuisineJournalServer.class, List.of("catalogueReady"),
                SchemeStore.class, List.of("configDirectory")).entrySet()) {
            for (var name : entry.getValue()) {
                var field = entry.getKey().getDeclaredField(name); field.setAccessible(true); fields.put(field, field.get(null));
            }
        }
        return () -> { for (var entry : fields.entrySet()) entry.getKey().set(null, entry.getValue()); };
    }

    static DatapackLoader.Result definitions(String name) {
        var id = ResourceLocation.parse("test:" + name);
        var objective = new ChallengeObjective(ChallengeObjective.Type.COOK_RECIPE, "", 1, false);
        var reward = new ChallengeReward(0, 0, 0, null, null, List.of(), List.of());
        var challenge = new ChallengeDefinition(id, ChallengeDefinition.Scope.PERMANENT, List.of(objective), reward, null, false);
        return new DatapackLoader.Result(List.of(challenge), List.of(new Milestone(id, Milestone.Type.MEALS_PREPARED, 1, id)),
                List.of(new CulinaryBadge(id, id)), List.of(), List.of());
    }

    static void assertPublished(CulinaryRegistry registry, DatapackLoader.Result data) {
        var id = data.badges().get(0).id();
        check(CuisineJournalServer.catalogueReady() && CulinaryRegistries.current() == registry
                && ChallengeRegistry.current().get(id) == data.challenges().get(0)
                && MilestoneTracker.all().get(0) == data.milestones().get(0)
                && CulinaryBadge.get(id) == data.badges().get(0), "observer saw mixed catalogue generations");
    }

    private static CulinaryRegistry registry() throws Exception {
        var constructor = CulinaryRegistry.class.getDeclaredConstructor(Map.class, List.class, CulinaryAudit.class,
                List.class, Map.class, Map.class);
        constructor.setAccessible(true);
        return constructor.newInstance(Map.of(), List.of(), CulinaryAudit.EMPTY, List.of(), Map.of(), Map.of());
    }

    private static void expectFailure(Runnable action) {
        try { action.run(); } catch (IllegalStateException expected) { return; }
        throw new AssertionError("expected failed preparation");
    }
    private static void write(Path path, String value) {
        try { Files.writeString(path, value); } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
