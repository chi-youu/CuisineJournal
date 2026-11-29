package com.chi__you.cuisinejournal.runtime;

public final class VerifyCookingSkillsRuntimeTest {
    @org.junit.jupiter.api.Test
    void originalBehavioralRegression() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        System.setProperty("cuisinejournal.skillsVersion", "0.19.2");
        com.chi__you.cuisinejournal.skills.CookingSkillsTest.main(new String[0]);
    }
}
