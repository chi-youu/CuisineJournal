package com.chi__you.dailytickprobe;

import com.chi__you.cuisinejournal.network.*;

import com.chi__you.cuisinejournal.challenge.DailyRotation;
import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.culinary.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/** Uses the real packet builder and counts deliveries independently for each recipient. */
public final class DailyStatisticsFixture {
    public static void verify(List<ServerPlayer> players) {
        var config = ConfigManager.server();
        boolean wasEnabled = config.challenges.enabled;
        var received = new IdentityHashMap<ServerPlayer, List<CuisineJournalPacket>>();
        players.forEach(p -> received.put(p, new ArrayList<>()));
        Network.useTransport(new Network.Transport() {
            public void toPlayer(ServerPlayer player, CuisineJournalPacket packet) { received.get(player).add(packet); }
            public void toServer(CuisineJournalPacket packet) { throw new AssertionError(packet); }
        });
        try {
            for (boolean better : List.of(false, true)) {
                ServerPacketHandler.clearDiscoveryUpdates();
                config.challenges.enabled = better;
                long day = better ? 12 : 7;
                long boundary = better ? 24000 : 22000;
                var calendar = new DailyCalendar();
                for (var player : players) {
                    int count = player == players.get(0) ? 3 : 5;
                    var profile = ProfileManager.get().of(player);
                    profile.streaks().recordDailyMeal(day, ResourceLocation.parse("minecraft:bread"), count);
                    profile.records().offerMealsInOneDay(count, day);
                }
                ServerPacketHandler.refreshDailyStatistics(calendar.observe(boundary - 1, better, day).day(), players);
                DailyRotation.invalidate(); // same-day reload must only invalidate rotating challenges
                ServerPacketHandler.refreshDailyStatistics(calendar.observe(boundary - 1, better, day).day(), players);
                received.values().forEach(events -> require(events.isEmpty(), "extra baseline/reload packet"));
                for (long time : List.of(boundary, boundary + 1, boundary - 1, boundary)) {
                    ServerPacketHandler.refreshDailyStatistics(calendar.observe(time, better, day).day(), players);
                }
                for (var player : players) {
                    var events = received.get(player);
                    require(events.size() == 1 && events.get(0) instanceof Packets.SyncStatistics, "expected exactly one statistics packet: " + events);
                    var packet = (Packets.SyncStatistics) events.get(0);
                    require(packet.day() == day + 1 && packet.mealsToday() == 0, "stale sidebar");
                    require(packet.mostMealsInOneDay() == (player == players.get(0) ? 3 : 5), "record changed");
                    events.clear();
                }
            }
            System.out.println("DAILY STATISTICS PASS: two players; Vanilla/BetterTime; reload, rewind; one packet; today=0, records=3/5");
        } finally {
            config.challenges.enabled = wasEnabled;
            ServerPacketHandler.clearDiscoveryUpdates();
            Network.useTransport(null);
        }
    }
    private static void require(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
}
