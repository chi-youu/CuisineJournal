package com.chi__you.cuisinejournal.food;

import net.neoforged.fml.ModList;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/** Central food-mode guard, including the explicit SOL runtime conflict. */
public final class CuisineFoodRuntime {
    private CuisineFoodRuntime() {
    }

    public static boolean active() {
        return CuisineFoodConfig.cuisineFoodSelected()
                && !ModList.get().isLoaded("sol_valheim");
    }

    public static boolean activeForCurrentThread() {
        if (isClientThread()) {
            return CuisineFoodClientState.active();
        }
        return active();
    }

    public static boolean isClientThread() {
        return FMLEnvironment.dist == Dist.CLIENT
                && com.chi__you.cuisinejournal.client.ClientConnectionRegistries.isClientThread();
    }
    public static net.minecraft.core.RegistryAccess registries() {
        net.minecraft.core.RegistryAccess value;
        if(isClientThread())value=ClientFoodRuleView.current().registries();
        else {
            var server=com.chi__you.cuisinejournal.CuisineJournalServer.server();
            value=server==null?null:server.registryAccess();
        }
        return value==null?net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(
                net.minecraft.core.registries.BuiltInRegistries.REGISTRY):value;
    }
}
