package com.chi__you.cuisinejournal.runtime;

public final class VerifyNativeFoodEffectTooltipRuntimeTest {
    @org.junit.jupiter.api.Test
    void originalBehavioralRegression() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        com.chi__you.cuisinejournal.client.tooltip.NativeFoodEffectTooltipTest.legacyQualityVisibility();
        com.chi__you.cuisinejournal.client.tooltip.NativeFoodEffectTooltipTest.main(new String[0]);
    }
}
