package com.chi__you.cuisinejournal.runtime;

public final class SaturatedHealingRuntimeTest {
    @org.junit.jupiter.api.Test
    void nativeFoodTickMarksOnlySaturatedHealingAndAlwaysClearsScope() {
        net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
        var player=org.mockito.Mockito.mock(net.minecraft.server.level.ServerPlayer.class);
        var level=org.mockito.Mockito.mock(net.minecraft.world.level.Level.class);
        org.mockito.Mockito.when(player.level()).thenReturn(level);
        org.mockito.Mockito.when(level.getDifficulty()).thenReturn(net.minecraft.world.Difficulty.NORMAL);
        org.mockito.Mockito.when(level.getGameRules()).thenReturn(new net.minecraft.world.level.GameRules());
        org.mockito.Mockito.when(player.isHurt()).thenReturn(true);
        var marked=new java.util.ArrayList<Boolean>();
        org.mockito.Mockito.doAnswer(call->{marked.add(com.chi__you.cuisinejournal.skills.SaturatedHealingScope.claim(player));return null;})
                .when(player).heal(org.mockito.ArgumentMatchers.anyFloat());
        var saturated=new net.minecraft.world.food.FoodData();saturated.setSaturation(6);
        for(int i=0;i<10;i++)saturated.tick(player);
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of(true),marked);
        org.junit.jupiter.api.Assertions.assertFalse(com.chi__you.cuisinejournal.skills.SaturatedHealingScope.claim(player));
        marked.clear();var hungry=new net.minecraft.world.food.FoodData();hungry.setSaturation(0);hungry.setFoodLevel(19);
        for(int i=0;i<80;i++)hungry.tick(player);
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of(false),marked);
    }

    @org.junit.jupiter.api.Test
    void callbacksAndPublishedThirstBodies() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        com.chi__you.cuisinejournal.skills.SaturatedHealingTest.main(new String[0]);
    }
}
