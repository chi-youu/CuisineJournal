package com.chi__you.cuisinejournal.runtime;

public final class VerifyCookingSkillsRuntimeTest {
    @org.junit.jupiter.api.Test
    void originalBehavioralRegression() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        com.chi__you.cuisinejournal.skills.CookingSkillsTest.main(new String[0]);
    }
}
