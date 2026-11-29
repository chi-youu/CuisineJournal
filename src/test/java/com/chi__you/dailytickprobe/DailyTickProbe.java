package com.chi__you.dailytickprobe;

import com.mojang.authlib.GameProfile;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod("dailytickprobe")
public final class DailyTickProbe {
    public DailyTickProbe() { MinecraftForge.EVENT_BUS.addListener(this::run); }
    private void run(ServerStartedEvent event) {
        var server = event.getServer();
        try {
            var players = List.of(FakePlayerFactory.get(server.overworld(), new GameProfile(UUID.randomUUID(), "DailyA")),
                    FakePlayerFactory.get(server.overworld(), new GameProfile(UUID.randomUUID(), "DailyB")));
            DailyStatisticsFixture.verify(List.copyOf(players));
            var player = players.get(0);
            RewardRetryFixture.verify(player, () -> player.totalExperience);
        } catch (Exception failure) { throw new AssertionError(failure); }
        finally { server.halt(false); }
    }
}
