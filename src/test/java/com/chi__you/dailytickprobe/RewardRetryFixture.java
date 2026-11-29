package com.chi__you.dailytickprobe;

import com.chi__you.cuisinejournal.challenge.*;
import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.culinary.ProfileManager;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import java.nio.file.Files;
import java.util.List;
import java.util.function.IntSupplier;

public final class RewardRetryFixture {
    public static void verify(ServerPlayer player, IntSupplier grantedXp) throws Exception {
        var manager = ProfileManager.get();
        var profile = manager.of(player);
        var config = ConfigManager.server();
        boolean wasEnabled = config.challenges.enabled;
        int originalAge = player.tickCount;
        var id = ResourceLocation.parse("test:reward_retry");
        var reward = new ChallengeReward(0, 0, 5, null, null, List.of(), List.of());
        var storage = manager.storage();
        var obstruction = storage.root().resolve(profile.playerId() + ".dat.tmp");
        int base = grantedXp.getAsInt();
        try {
            RewardDelivery.enqueue(profile, id, 7, reward);
            Files.createDirectories(storage.root());
            Files.createDirectory(obstruction); // fail the same real save required before external effects
            try { RewardDelivery.drain(player, profile); }
            finally { Files.delete(obstruction); }
            require(grantedXp.getAsInt() == base && profile.rewardDeliveries().size() == 1, "failed save must retain pending XP");
            config.challenges.enabled = false;
            player.tickCount = 20;
            ChallengeManager.prepare(player, profile); // opening the journal isn't a delivery scheduler
            for (int serverTick = 8; serverTick < 20; serverTick++) {
                player.tickCount = serverTick - 7;
                ChallengeManager.tickOnline(serverTick, List.of(player));
            }
            require(grantedXp.getAsInt() == base && !profile.rewardDeliveries().isEmpty(), "reward ran before server tick 20");
            player.tickCount = 13;
            ChallengeManager.tickOnline(20, List.of(player));
            require(grantedXp.getAsInt() == base + 5 && profile.rewardDeliveries().isEmpty(), "missed retry with player 7 ticks late");
            player.tickCount = 33;
            ChallengeManager.tickOnline(40, List.of(player));
            var reloaded = storage.load(profile.playerId());
            RewardDelivery.drain(player, reloaded);
            require(reloaded.rewardDeliveries().isEmpty() && grantedXp.getAsInt() == base + 5, "repeated reward after restore");
            RewardDelivery.enqueue(profile, id, 8, reward);
            RewardDelivery.drain(player, profile);
            require(grantedXp.getAsInt() == base + 10 && profile.rewardDeliveries().isEmpty(), "active drain must grant immediately");
            RewardDelivery.enqueue(profile, id, 9, reward);
            profile.rewardDeliveries().getCompound(0).getList("actions", Tag.TAG_COMPOUND).getCompound(0).putInt("state", 2);
            ChallengeManager.tickOnline(60, List.of(player));
            require(grantedXp.getAsInt() == base + 10 && profile.rewardDeliveries().size() == 1, "uncertain external XP must remain for review");
            System.out.println("REWARD RETRY PASS: first save failed; server 20/player 13 granted 5 XP; next cycle and restore granted 0; active drain granted 5; review granted 0");
        } finally { config.challenges.enabled = wasEnabled; player.tickCount = originalAge; }
    }
    private static void require(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
}
