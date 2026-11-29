package com.chi__you.cuisinejournal.runtime;
import com.chi__you.rackscope.RackScopeFixture;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.mockito.Mockito.*;
public final class RackScopeRuntimeTest {
    @Test void rackOwnershipAcrossNestedAndAbortedTicks(){
        net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
        var a=mock(ServerPlayer.class); var b=mock(ServerPlayer.class);
        when(a.getUUID()).thenReturn(new UUID(1,1)); when(b.getUUID()).thenReturn(new UUID(1,2));
        RackScopeFixture.verify(mock(Level.class),a,b);
    }
}
