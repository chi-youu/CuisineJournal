package com.chi__you.ironchefprobe;

import com.chi__you.cuisinejournal.CuisineJournalServer;
import com.chi__you.cuisinejournal.challenge.ChallengeManager;
import com.chi__you.cuisinejournal.challenge.ChallengeRegistry;
import com.chi__you.cuisinejournal.culinary.CulinaryClock;
import com.chi__you.cuisinejournal.culinary.ProfileManager;
import com.chi__you.cuisinejournal.network.CuisineJournalPacket;
import com.chi__you.cuisinejournal.network.JournalSyncPackets;
import com.chi__you.cuisinejournal.network.Network;
import com.chi__you.cuisinejournal.network.ServerPacketHandler;
import com.chi__you.cuisinejournal.progression.ProgressionService;
import com.chi__you.cuisinejournal.recipe.CulinaryRegistries;
import com.chi__you.cuisinejournal.recipe.RecipeEntry;
import com.chi__you.cuisinejournal.tracking.CulinaryCredit;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

/** Runs inside an isolated server with the production mod and its normal listeners. */
@Mod("ironchefprobe")
public final class IronChefProbe {
    private static final ResourceLocation CHALLENGE = ResourceLocation.parse("cuisinejournal:iron_chef");
    private final Map<UUID, JournalSyncPackets.Progress> received = new HashMap<>();
    private int checks;

    public IronChefProbe() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::run);
    }

    private void run(ServerStartedEvent event) {
        var server = event.getServer();
        Network.useTransport(new Network.Transport() {
            public void toPlayer(ServerPlayer player, CuisineJournalPacket packet) {
                if (packet instanceof JournalSyncPackets.Progress) {
                    var buffer = new FriendlyByteBuf(Unpooled.buffer());
                    try {
                        packet.write(buffer);
                        received.put(player.getUUID(), (JournalSyncPackets.Progress) Network.decode(packet.id(), buffer));
                        require(!buffer.isReadable(), "progress packet has trailing bytes");
                    } finally {
                        buffer.release();
                    }
                }
            }

            public void toServer(CuisineJournalPacket packet) {
                throw new AssertionError("unexpected client request " + packet.id());
            }
        });
        try {
            require(ChallengeRegistry.current().get(CHALLENGE) != null, "real Iron Chef resource was not loaded");
            var player = FakePlayerFactory.get(server.overworld(), new GameProfile(UUID.randomUUID(), "IronChefA"));
            var other = FakePlayerFactory.get(server.overworld(), new GameProfile(UUID.randomUUID(), "IronChefB"));
            var registry = CulinaryRegistries.current();
            var recipes = registry.entries().stream()
                    .filter(entry -> entry.target().equals(registry.preparationTarget(entry.target())))
                    .filter(entry -> !registry.preparationRecipes(entry.target()).isEmpty())
                    .sorted(Comparator.comparing(entry -> entry.target().toString()))
                    .limit(10).map(entry -> registry.preparationRecipes(entry.target()).get(0)).toList();
            require(recipes.size() == 10, "isolated registry has fewer than ten dishes");
            long day = CulinaryClock.day(server);
            for (int i = 0; i < recipes.size(); i++) {
                var recipe = recipes.get(i);
                prepare(player, recipe, i % 3 == 0 ? 8 : 1);
                expect(player, i + 1, i == 9);
                prepare(player, recipe, 64);
                expect(player, i + 1, i == 9);
                require(CulinaryClock.day(server) == day, "test accidentally crossed a day boundary");
                if (i == 1) {
                    prepare(other, recipes.get(0), 1);
                    prepare(other, recipes.get(1), 1);
                    expect(other, 2, false);
                    expect(player, 2, false);
                }
                if (i == 3) {
                    var profiles = ProfileManager.get();
                    var previous = profiles.of(player);
                    profiles.onQuit(player);
                    require(profiles.of(player) != previous, "profile did not leave the online cache");
                    ServerPacketHandler.forgetJournalSync(player);
                    expect(player, 4, false);
                }
                if (i == 5) {
                    CuisineJournalServer.reload();
                    expect(player, 6, false);
                    expect(other, 2, false);
                }
                System.out.println("IRON CHEF STEP " + (i + 1) + " " + recipe.masteryTarget());
            }
            server.overworld().setDayTime(server.overworld().getDayTime() + 24000);
            require(CulinaryClock.day(server) == day + 1, "calendar did not advance one day");
            expect(player, 10, true);
            expect(other, 0, false);
            prepare(other, recipes.get(2), 1);
            expect(other, 1, false);
            prepare(other, recipes.get(3), 8);
            expect(other, 2, false);
            System.out.println("IRON CHEF PASS " + checks
                    + " checks; real credit/events/calendar/profile IO/reload/two players/wire progress/rollover");
        } finally {
            Network.useTransport(null);
            server.halt(false);
        }
    }

    private void prepare(ServerPlayer player, RecipeEntry recipe, int amount) {
        var ingredients = new HashSet<ResourceLocation>();
        for (var slot : recipe.ingredients()) {
            if (!slot.items().isEmpty()) ingredients.add(slot.items().get(0));
        }
        received.remove(player.getUUID());
        ProgressionService.credit(new CulinaryCredit(player, recipe.masteryTarget(), amount, recipe.method(),
                CulinaryCredit.Source.MENU, ingredients, false));
        var record = ProfileManager.get().of(player).peekMeal(recipe.masteryTarget());
        require(record != null && record.hasEverBeenPrepared(), "credit did not reach meal record " + recipe.masteryTarget());
        ServerPacketHandler.flushDiscoveryUpdates();
        var state = ProfileManager.get().of(player).peekChallenge(CHALLENGE);
        var packet = received.get(player.getUUID());
        require(state != null && packet != null, "normal preparation did not send challenge progress");
        var view = packet.challenges().stream().filter(value -> value.id().equals(CHALLENGE)).findFirst().orElseThrow();
        require(view.progress() == state.progress(0) && view.objectives().get(0).progress() == state.progress(0)
                        && view.completed() == state.isCompleted(),
                "automatic preparation packet differs from authoritative challenge state " + view);
    }

    private void expect(ServerPlayer player, int count, boolean completed) {
        var profile = ProfileManager.get().of(player);
        ChallengeManager.prepare(player, profile);
        var state = profile.peekChallenge(CHALLENGE);
        require(state != null && state.progress(0) == count && state.isCompleted() == completed,
                "authoritative count expected " + count + ", got " + (state == null ? "missing" : state.save()));
        ServerPacketHandler.sendExtras(player);
        var packet = received.get(player.getUUID());
        require(packet != null, "no progress packet for " + player.getUUID());
        var view = packet.challenges().stream().filter(value -> value.id().equals(CHALLENGE)).findFirst().orElseThrow();
        require(view.progress() == count && view.objectives().get(0).progress() == count
                        && view.completed() == completed && view.goal() == 10,
                "wire challenge view differs from server state " + view);
    }

    private void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
        checks++;
    }
}
