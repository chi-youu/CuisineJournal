package com.chi__you.cuisinejournal.runtime;

import com.chi__you.cuisinejournal.culinary.*;
import com.chi__you.dailytickprobe.DailyStatisticsFixture;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.Test;
import org.mockito.MockMakers;
import java.util.*;
import static org.mockito.Mockito.*;

public final class DailyStatisticsRuntimeTest {
    @Test void sidebarRollsOverWithoutCooking() {
        var settings = withSettings().mockMaker(MockMakers.INLINE);
        var manager = mock(ProfileManager.class, settings);
        var players = List.of(mock(ServerPlayer.class, settings), mock(ServerPlayer.class, settings));
        try (var managers = mockStatic(ProfileManager.class, settings)) {
            managers.when(ProfileManager::get).thenReturn(manager);
            for (var player : players) when(manager.of(player)).thenReturn(new CulinaryProfile(UUID.randomUUID()));
            DailyStatisticsFixture.verify(players);
        }
    }
}
