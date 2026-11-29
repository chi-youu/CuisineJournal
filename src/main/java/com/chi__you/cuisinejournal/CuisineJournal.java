package com.chi__you.cuisinejournal;

import com.chi__you.cuisinejournal.forge.ForgeNetwork;
import org.slf4j.Logger;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.config.ModConfig;
import com.chi__you.cuisinejournal.food.CuisineFoodConfig;

@Mod(CuisineJournal.MOD_ID)
public final class CuisineJournal {
    public static final String MOD_ID = Constants.MOD_ID;
    public static final Logger LOGGER = CuisineJournalLog.LOGGER;

    public CuisineJournal(IEventBus modBus, ModContainer container) {
        modBus.addListener(com.chi__you.cuisinejournal.compat.UnificationRulePack::register);
        com.chi__you.cuisinejournal.food.CuisineEffects.register(modBus);
        com.chi__you.foodinteractions.FoodInteractionRecipes.register(false);
        container.registerConfig(ModConfig.Type.COMMON, CuisineFoodConfig.SPEC);
        CuisineJournalBootstrap.initialize();
        com.chi__you.cuisinejournal.skills.SkillsIntegration.install();
        ForgeNetwork.register(modBus);
        if (net.neoforged.fml.ModList.get().isLoaded("jeed")) {
            com.chi__you.cuisinejournal.compat.jeed.CuisineJeedCompat.register();
        }
    }
}
