package com.chi__you.cuisinejournal.runtime;

import org.junit.jupiter.api.Test;

public final class LetsDoRewrittenStationsRuntimeTest {
    @Test void snapshotsAndManualWindows() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        com.chi__you.cuisinejournal.tracking.LetsDoStationPortTest.main(new String[0]);
    }
}
