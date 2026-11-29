package com.chi__you.cuisinejournal.runtime;

public final class CatalogueReloadRuntimeTest {
    @org.junit.jupiter.api.BeforeAll static void bootstrap() {
        net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap();
    }
    @org.junit.jupiter.api.Test
    void actualRefreshOrder(@org.junit.jupiter.api.io.TempDir java.nio.file.Path directory) throws Exception {
        com.chi__you.cuisinejournal.CatalogueReloadPlatformFixture.verify(directory);
    }
    @org.junit.jupiter.api.Test
    void publicationAndRollback() throws Exception {
        com.chi__you.cuisinejournal.CatalogueReloadTest.main(new String[0]);
    }
}
