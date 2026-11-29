package com.chi__you.rackscope;
import com.mojang.authlib.GameProfile;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.UUID;
@Mod("rackscopeprobe") public final class RackScopeProbe {
    public RackScopeProbe(){MinecraftForge.EVENT_BUS.addListener(this::run);}
    private void run(ServerStartedEvent event){var server=event.getServer();var level=server.overworld();
        try { RackScopeFixture.verify(level, FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"RackA")), FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"RackB"))); }
        finally {server.halt(false);}
    }
}
