package com.chi__you.cuisinejournal.runtime;

public final class ConfigInitializationRuntimeTest {
    @org.junit.jupiter.api.Test
    void clientThenServerInitializationAndExistingOverrides() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        com.chi__you.cuisinejournal.config.ConfigInitializationTest.main(new String[0]);
    }
}
