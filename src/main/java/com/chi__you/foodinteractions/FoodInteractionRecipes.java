package com.chi__you.foodinteractions;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Server-side display recipe generation, synced natively through RecipeManager before JEI reload. */
public final class FoodInteractionRecipes {
    private static final Logger LOG = LoggerFactory.getLogger("Food Interaction Recipes");
    private static boolean registered;
    private static Object lastRecipeSnapshot;
    private static ResourceLocation lastRecipeId;
    private static net.minecraft.world.item.crafting.RecipeManager lastManager;

    private FoodInteractionRecipes() {}

    public static synchronized void register(boolean standalone, IEventBus modBus) {
        if (registered) return;
        if (!standalone && ModList.get().isLoaded(InteractionDisplay.NAMESPACE)) return;
        registered = true;
        FoodInteractionRegistry.register(modBus);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, FoodInteractionRecipes::starting);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, FoodInteractionRecipes::tags);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, FoodInteractionRecipes::sync);
    }

    public static boolean isRegistered() {
        return registered;
    }

    private static void starting(ServerAboutToStartEvent event) { rebuild(event.getServer(), true); }

    private static void tags(TagsUpdatedEvent event) {
        if (event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) rebuild(server, true);
    }

    private static void sync(OnDatapackSyncEvent event) { rebuild(event.getPlayerList().getServer(), false); }

    public static synchronized void rebuild(MinecraftServer server, boolean force) {
        if (server == null || !registered) return;
        var manager = server.getRecipeManager();
        if (!force && manager == lastManager) {
            if (lastRecipeId == null) return;
            Object current = manager.byKey(lastRecipeId).map(RecipeHolder::value).orElse(null);
            if (current == lastRecipeSnapshot) return;
        }
        List<RecipeHolder<?>> recipes = new ArrayList<>(manager.getRecipes());
        recipes.removeIf(LycheeDisplayAccess::generated);
        Set<ResourceLocation> existing = new HashSet<>();
        List<String> report = new ArrayList<>();
        for (RecipeHolder<?> recipe : recipes) {
            try {
                List<ItemStack> outputs = new ArrayList<>();
                outputs.add(recipe.value().getResultItem(server.registryAccess()));
                outputs.addAll(LycheeDisplayAccess.outputs(recipe));
                try {
                    Object raw = recipe.value().getClass().getMethod("getResults").invoke(recipe.value());
                    if (raw instanceof List<?> list) {
                        for (Object value : list) if (value instanceof ItemStack stack) outputs.add(stack);
                    }
                } catch (NoSuchMethodException ignored) {}
                for (ItemStack output : outputs) {
                    if (output != null && !output.isEmpty()) existing.add(BuiltInRegistries.ITEM.getKey(output.getItem()));
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                report.add(recipe.id() + "\tunreadable_existing_recipe\t" + failure.getMessage());
            }
        }
        var rules = InteractionRules.load(server.getResourceManager());
        var scan = FoodInteractionScanner.scan(rules);
        report.addAll(scan.report());
        int added = 0;
        ResourceLocation generatedId = null;
        Recipe<?> generatedRecipe = null;
        for (InteractionDisplay entry : scan.entries()) {
            if (!InteractionRules.shouldGenerate(entry.output(), existing, true)) {
                report.add(entry.recipeId() + "\tskipped_existing_recipe\t" + entry.output());
                continue;
            }
            try {
                FoodInteractionRecipe recipe = FoodInteractionRecipe.fromDisplay(entry);
                ResourceLocation id = entry.recipeId();
                recipes.add(new RecipeHolder<>(id, recipe));
                if (generatedId == null) {
                    generatedId = id;
                    generatedRecipe = recipe;
                }
                added++;
                report.add(id + "\tgenerated\t" + entry.output() + "\t" + entry.evidence());
            } catch (RuntimeException | LinkageError failure) {
                report.add(entry.recipeId() + "\tfailed_generation\t" + failure.getMessage());
            }
        }
        manager.replaceRecipes(recipes);
        lastManager = manager;
        lastRecipeId = generatedId;
        lastRecipeSnapshot = generatedRecipe;
        try {
            Files.writeString(FMLPaths.CONFIGDIR.get().resolve("food-interaction-recipes-audit.tsv"),
                    "entry\tstatus\tdetail\n" + String.join("\n", report) + "\n", StandardCharsets.UTF_8);
        } catch (java.io.IOException failure) {
            LOG.warn("Could not write interaction audit", failure);
        }
        LOG.info("Generated {} missing food-interaction display recipes ({} candidates)", added, scan.entries().size());
    }
}
