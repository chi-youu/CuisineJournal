package com.chi__you.cuisinejournal;

import com.chi__you.cuisinejournal.api.FoodDefinitionsReloadedEvent;
import com.chi__you.cuisinejournal.challenge.*;
import com.chi__you.cuisinejournal.config.*;
import com.chi__you.cuisinejournal.culinary.*;
import com.chi__you.cuisinejournal.data.*;
import com.chi__you.cuisinejournal.food.*;
import com.chi__you.cuisinejournal.milestone.MilestoneTracker;
import com.chi__you.cuisinejournal.network.*;
import com.chi__you.cuisinejournal.progression.*;
import com.chi__you.cuisinejournal.recipe.*;
import com.chi__you.cuisinejournal.tracking.RecipeWorkstationAudit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.dedicated.DedicatedPlayerList;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.common.NeoForge;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public final class CatalogueReloadPlatformFixture {
    private static <T> T inline(Class<T> concreteType) {
        return mock(concreteType, withSettings().mockMaker(org.mockito.MockMakers.INLINE));
    }

    private static <T> org.mockito.MockedStatic<T> scoped(Class<T> type) {
        return mockStatic(type, withSettings().mockMaker(org.mockito.MockMakers.INLINE));
    }

    public static void verify(Path directory) throws Exception {
        var server = inline(DedicatedServer.class);
        var world = inline(ServerLevel.class);
        var playerList = inline(DedicatedPlayerList.class);
        var resources = ResourceManager.Empty.INSTANCE;
        var recipes = new RecipeManager(RegistryAccess.EMPTY);
        when(server.overworld()).thenReturn(world);
        when(server.getPlayerList()).thenReturn(playerList);
        when(server.getResourceManager()).thenReturn(resources);
        when(server.registryAccess()).thenReturn(RegistryAccess.EMPTY);
        when(server.getRecipeManager()).thenReturn(recipes);
        when(world.getSeed()).thenReturn(42L);
        var players = List.of(inline(ServerPlayer.class), inline(ServerPlayer.class), inline(ServerPlayer.class));
        when(playerList.getPlayers()).thenReturn(players);
        var observed = new ArrayList<String>();
        var data = CatalogueReloadTest.definitions("published");
        var candidate = inline(CulinaryRegistry.class);
        var dish = inline(MealEntry.class);
        var item = ResourceLocation.parse("minecraft:bread");
        when(dish.target()).thenReturn(item);
        when(candidate.entries()).thenReturn(List.of(dish));
        var recipe = inline(RecipeEntry.class);
        when(candidate.preparationRecipes(item)).thenReturn(List.of(recipe));
        var state = new TodayDishState();
        var history = new DailyChallengeHistory(); history.select(3, List.of());
        var manager = inline(ProfileManager.class);
        var initial = new LocalEditSnapshot(directory);
        var publication = CatalogueReloadTest.preserveDefinitions();
        var oldConfig = ConfigManager.server();
        var config = new ServerConfig(); config.foodModeDefaults.lastAppliedMode = "vanilla";
        config.challenges.enabled = true; ConfigManager.restoreRuntime(config);
        Consumer<FoodDefinitionsReloadedEvent> listener = event -> {
            CatalogueReloadTest.assertPublished(candidate, data);
            observed.add("event"); throw new IllegalStateException("platform observer");
        };
        NeoForge.EVENT_BUS.addListener(FoodDefinitionsReloadedEvent.class, listener);
        try (var packs = scoped(DatapackLoader.class); var registries = scoped(CulinaryRegistries.class);
             var calendar = scoped(DailyCalendar.class); var today = scoped(TodayDishService.class);
             var histories = scoped(DailyChallengeHistory.class); var profiles = scoped(ProfileManager.class);
             var challenges = scoped(ChallengeManager.class); var packets = scoped(ServerPacketHandler.class);
             var audit = scoped(RecipeWorkstationAudit.class); var skills = scoped(com.chi__you.cuisinejournal.skills.SkillsIntegration.class);
             var food = scoped(CuisineFoodSync.class); var foodDirectory = scoped(CuisineFoodCatalogueSync.class);
             var milestones = scoped(MilestoneTracker.class); var bonuses = scoped(CookingBonuses.class);
             var mode = scoped(CuisineFoodRuntime.class)) {
            packs.when(() -> DatapackLoader.load(resources)).thenReturn(data);
            registries.when(CulinaryRegistries::rollbackPoint).thenCallRealMethod();
            registries.when(CulinaryRegistries::current).thenCallRealMethod();
            registries.when(() -> CulinaryRegistries.publish(any())).thenCallRealMethod();
            registries.when(() -> CulinaryRegistries.prepare(anyCollection(), same(RegistryAccess.EMPTY), any(), anyList())).thenReturn(candidate);
            milestones.when(() -> MilestoneTracker.prepare(anyCollection())).thenCallRealMethod();
            milestones.when(MilestoneTracker::all).thenCallRealMethod();
            calendar.when(() -> DailyCalendar.current(server)).thenReturn(new DailyCalendar.Snapshot(3, 100));
            today.when(() -> TodayDishService.state(server)).thenReturn(state);
            today.when(() -> TodayDishService.refresh(server, true)).thenCallRealMethod();
            histories.when(() -> DailyChallengeHistory.get(server)).thenReturn(history);
            profiles.when(ProfileManager::get).thenReturn(manager);
            for (var player : players) {
                int number = players.indexOf(player) + 1;
                today.when(() -> TodayDishService.visit(player)).thenAnswer(call -> mark(observed, "visit", number, true));
                today.when(() -> TodayDishService.sync(player)).thenAnswer(call -> mark(observed, "today", number, true));
                challenges.when(() -> ChallengeManager.prepare(player, null)).thenAnswer(call -> mark(observed, "prepare", number, true));
                packets.when(() -> ServerPacketHandler.sendExtras(player)).thenAnswer(call -> mark(observed, "extras", number, false));
                packets.when(() -> ServerPacketHandler.sendEverything(player)).thenAnswer(call -> {
                    mark(observed, "full", number, false);
                    if (number == 2) new Packets.SyncCategoryEditor(List.of(), List.of(), Map.of("x".repeat(513), 1L));
                    return null;
                });
                foodDirectory.when(() -> CuisineFoodCatalogueSync.send(player)).thenAnswer(call -> mark(observed, "food", number, false));
            }
            Runnable notify = CuisineJournalServer.commitCulinaryRegistry(server, directory);
            assertTrue(observed.isEmpty());
            notify.run();
            assertEquals(List.of("event", "visit1", "visit2", "visit3", "today1", "today2", "today3",
                    "prepare1", "extras1", "prepare2", "prepare3", "extras3", "full1", "food1", "full2", "food2", "full3", "food3"), observed);
            CatalogueReloadTest.assertPublished(candidate, data);
        } finally {
            NeoForge.EVENT_BUS.unregister(listener); initial.restore(); publication.close(); ConfigManager.restoreRuntime(oldConfig);
        }
    }

    private static Void mark(List<String> observed, String stage, int number, boolean failSecond) {
        observed.add(stage + number);
        if (failSecond && number == 2) throw new IllegalStateException("fixture: " + stage);
        return null;
    }
}
