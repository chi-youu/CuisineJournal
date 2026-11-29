package com.chi__you.cuisinejournal.food;

import com.chi__you.cuisinejournal.compat.VillagerFoodTrades;
import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.culinary.MealStamp;
import com.chi__you.cuisinejournal.recipe.*;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.food.FoodProperties;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Separate JavaExec process with an actual platform config, item stacks, and a one-dish catalogue. */
public final class FoodQualityBonusesTest {
    public static void main(String[] args) throws Exception {
        var noFiles = List.<net.neoforged.fml.loading.moddiscovery.ModFile>of();
        net.neoforged.fml.loading.LoadingModList.of(noFiles, noFiles, List.of(), List.of(), Map.of());
        var mods = net.neoforged.fml.ModList.of(noFiles, List.of());
        var loaded = mods.getClass().getDeclaredMethod("setLoadedMods", List.class);
        loaded.setAccessible(true);
        loaded.invoke(mods, List.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var apple = new ItemStack(Items.APPLE);
        var bread = new ItemStack(Items.BREAD);
        var iron = new ItemStack(Items.RAW_IRON);
        var original = new FoodProperties.Builder().nutrition(4).saturationModifier(0.4F).build();
        check(!CuisineFoodConfig.SPEC.isLoaded() && CuisineVanillaBonuses.properties(apple, original) == original,
                "queries during registration preserve the original food properties");
        loadConfig();
        var breadId = ResourceLocation.parse("minecraft:bread");
        var recipe = new RecipeEntry(ResourceLocation.parse("test:bread"), ResourceLocation.parse("minecraft:crafting"),
                CookingMethod.CRAFTING, breadId, 1, List.of(), "test");
        var dish = new MealEntry(breadId, null, "minecraft", List.of(recipe), Set.of(CookingMethod.CRAFTING),
                Set.of(), FoodCategory.OTHER_FOOD, 0, 0);
        var ctor = CulinaryRegistry.class.getDeclaredConstructor(Map.class, List.class, CulinaryAudit.class,
                List.class, Map.class, Map.class);
        ctor.setAccessible(true);
        CulinaryRegistries.publish(ctor.newInstance(Map.of(breadId, dish), List.of(dish), CulinaryAudit.EMPTY,
                List.of(), Map.of(), Map.of()));

        var adjusted = CuisineVanillaBonuses.properties(apple, original);
        check(adjusted.nutrition() == 4 && near(FoodPropertiesAccess.modifier(adjusted), .625), "natural food has five-star saturation and ordinary hunger");
        check(MealStamp.read(apple) == null && VillagerFoodTrades.qualityBonus(apple) == 0,
                "natural quality is never stored or paid as a cooked trade");
        check(CuisineStarBonuses.fillsCapacity(apple) && !CuisineStarBonuses.fillsCapacity(iron),
                "five-star capacity fill applies only to food");
        check(CuisineVanillaBonuses.properties(bread, original) == original,
                "an unmarked craftable dish retains base nutrition");
        check(CuisineVanillaBonuses.calculate(4, .4F, iron).equals(new CuisineVanillaBonuses.Nutrition(4, .4F)),
                "even a caller supplying nutrition cannot give raw iron a star bonus");
        var old = new MealStamp(1, true, 5, null, "legacy");
        var legacy = new net.minecraft.nbt.CompoundTag();
        legacy.putInt("stars", 1);
        legacy.putBoolean("perfect", true);
        com.chi__you.cuisinejournal.data.StackData.put(apple, MealStamp.ROOT, legacy);
        adjusted = CuisineVanillaBonuses.properties(apple, original);
        check(adjusted.nutrition() == 4 && near(FoodPropertiesAccess.modifier(adjusted), .625) && VillagerFoodTrades.qualityBonus(apple) == 0,
                "a legacy perfect mark on natural food cannot grant perfect nutrition or payment");
        old.write(bread);
        adjusted = CuisineVanillaBonuses.properties(bread, original);
        check(adjusted.nutrition() == 6 && near(FoodPropertiesAccess.modifier(adjusted), .44) && VillagerFoodTrades.qualityBonus(bread) == 2,
                "craftable food retains actual perfect nutrition and trade payment");
        var config = ConfigManager.server();
        for (boolean mastery : List.of(true, false)) {
            config.mastery.enabled = mastery;
            config.mastery.bonuses.enabled = !mastery;
            check(CuisineVanillaBonuses.properties(apple, original) == original && !CuisineStarBonuses.fillsCapacity(apple)
                            && VillagerFoodTrades.qualityBonus(bread) == 0, "both player bonus switches gate payouts");
        }
        config.mastery.enabled = true;
        config.mastery.bonuses.enabled = true;

        var temp = Files.createTempDirectory("cuisine-flavor-calculation-");
        try {
            IngredientCatalogueConfig.load(temp);
            var binding = IngredientCatalogueConfig.Flavor.fromJson(JsonParser.parseString("""
                    {"source":true,"stages":[{"min_stars":0,"drink_modifiers":{"drink_bonus_multiplier":0.05}},
                    {"min_stars":5,"drink_modifiers":{"drink_bonus_multiplier":0.4}}]}
                    """).getAsJsonObject());
            var honeyId = ResourceLocation.parse("minecraft:honey_bottle");
            var ironId = ResourceLocation.parse("minecraft:raw_iron");
            check(IngredientCatalogueConfig.replaceLocalFlavors(Map.of(honeyId, binding, breadId, binding, ironId, binding), Map.of()),
                    "test bindings installed");
            var honey = new ItemStack(Items.HONEY_BOTTLE);
            check(CuisineFoodDefinition.from(honey).drink() && near(CuisineFoodStats.drinkBonus(honey, null), .5), "drink calculation selects the natural five-star stage");
            check(near(CuisineFoodStats.drinkBonus(bread, null), .15), "drink modifiers evaluated on a crafted food still use its actual lower stage");
            check(CuisineFlavorEffects.resolveStack(iron, true).modifiers().equals(FlavorModifiers.NONE),
                    "even explicitly configured ore cannot activate a zero-star flavor");
        } finally {
            Files.deleteIfExists(temp.resolve("cuisinejournal-ingredients.json"));
            Files.delete(temp);
        }
        CuisineFoodConfig.FOOD_SYSTEM.set("valheim");
        config.mastery.bonuses.valheimDurationPerStar = .1;
        var active = CuisineFoodDefinition.from(apple);
        check(active != null && active.durationTicks() == 7200, "Valheim natural food scales a 4800-tick duration at five stars");
        config.mastery.bonuses.enabled = false;
        check(CuisineFoodDefinition.from(apple).durationTicks() == 4800, "disabling player bonuses restores base Valheim duration");
        // Only the presence check belongs to our integration. The actual SOL jar need not run in this process.
        var index = mods.getClass().getDeclaredField("indexedMods");
        index.setAccessible(true);
        var loadedModIds = new java.util.HashMap<String, Object>();
        loadedModIds.put("sol_valheim", null);
        index.set(mods, loadedModIds);
        config.mastery.bonuses.enabled = true;
        adjusted = CuisineVanillaBonuses.properties(apple, original);
        check(!CuisineFoodRuntime.active() && near(FoodPropertiesAccess.modifier(adjusted), .625),
                "when SOL owns the slots, the fallback vanilla nutrition still uses natural food quality");
        System.out.println("FoodQualityBonusesTest passed");
    }

    private static void loadConfig() throws Exception {
        var data = CommentedConfig.inMemory();
        var spec = CuisineFoodConfig.SPEC;
        spec.correct(data);
        var ctor = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(
                CommentedConfig.class, java.nio.file.Path.class, net.neoforged.fml.config.ModConfig.class);
        ctor.setAccessible(true);
        spec.acceptConfig((net.neoforged.fml.config.IConfigSpec.ILoadedConfig) ctor.newInstance(data, null, null));
        spec.afterReload();
    }
    private static boolean near(double a, double b) { return Math.abs(a - b) < 1e-5; }
    private static void check(boolean result, String message) { if (!result) throw new AssertionError(message); }
}
