package com.chi__you.cuisinejournal.runtime;

import com.chi__you.cuisinejournal.culinary.*;
import com.chi__you.cuisinejournal.data.ProfileStorage;
import com.chi__you.dailytickprobe.RewardRetryFixture;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockMakers;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import static org.mockito.Mockito.*;

public final class RewardRetryRuntimeTest {
    @Test void pendingXpRetriesAtServerTickTwenty(@TempDir Path directory) throws Exception {
        var settings = withSettings().mockMaker(MockMakers.INLINE);
        var manager = mock(ProfileManager.class, settings);
        var player = mock(ServerPlayer.class, settings);
        var id = UUID.randomUUID();
        var xp = new AtomicInteger();
        when(player.getUUID()).thenReturn(id);
        doAnswer(inv -> { xp.addAndGet(inv.getArgument(0)); return null; }).when(player).giveExperiencePoints(anyInt());
        when(manager.of(player)).thenReturn(new CulinaryProfile(id));
        when(manager.storage()).thenReturn(new ProfileStorage(directory));
        try (var managers = mockStatic(ProfileManager.class, settings)) {
            managers.when(ProfileManager::get).thenReturn(manager);
            RewardRetryFixture.verify(player, xp::get);
        }
    }
}
