package com.chi__you.cuisinejournal.runtime;

public final class VerifyClientPresentationRuntimeTest {
    @org.junit.jupiter.api.Test
    void originalBehavioralRegression() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        com.chi__you.cuisinejournal.client.ClientPresentationTest.main(new String[0]);
    }
}
