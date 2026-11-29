package com.chi__you.cuisinejournal.runtime;

public final class VerifyFoodVariantIdentityRuntimeTest {
    @org.junit.jupiter.api.Test
    void originalBehavioralRegression() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        com.chi__you.cuisinejournal.food.FoodVariantIdentityTest.main(new String[0]);
    }
}
