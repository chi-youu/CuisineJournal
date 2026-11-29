package com.chi__you.cuisinejournal.recipe;

import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;

/** Native simple types, actual classifier policy, and bytecode guards for every reader. */
public final class RecipeTypeIdsTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        int registrySize = BuiltInRegistries.RECIPE_TYPE.size();
        check(RecipeTypeIds.resolve(null) == null, "null remains unknown");
        check(id("minecraft:crafting").equals(RecipeTypeIds.resolve(RecipeType.CRAFTING)),
                "registry ID wins even when vanilla toString has no namespace");
        check(RecipeTypeIds.resolve(RecipeType.simple(id("minecraft:crafting"))) == null,
                "an unregistered impostor cannot claim an existing type ID");
        RecipeType<?> unknown = new RecipeType<>() {};
        check(RecipeTypeIds.resolve(unknown) == null, "anonymous object names are not IDs");
        RecipeType<?> misleading = new RecipeType<>() {
            @Override public String toString() { return "kaleidoscope_cookery:pot"; }
        };
        check(RecipeTypeIds.resolve(misleading) == null, "arbitrary toString is not trusted");
        RecipeType<?> throwing = new RecipeType<>() {
            @Override public String toString() { throw new AssertionError("must not inspect arbitrary implementations"); }
        };
        check(RecipeTypeIds.resolve(throwing) == null, "unknown implementations are not invoked");

        for (String path : List.of("pot", "flex_pot", "chopping_board", "stockpot", "flex_stockpot",
                "millstone", "steamer", "teapot", "bamboo_tray")) {
            ResourceLocation expected = id("kaleidoscope_cookery:" + path);
            RecipeType<?> type = RecipeType.simple(expected);
            check(BuiltInRegistries.RECIPE_TYPE.getKey(type) == null, "native simple does not register " + path);
            check(expected.equals(RecipeTypeIds.resolve(type)), "recover exact supplied ID " + path);
            var classifier = new RecipeClassifier(EligibilityRules.DEFAULT, RegistryAccess.EMPTY);
            var classification = classifier.classify(new net.minecraft.world.item.crafting.RecipeHolder<>(id("test:unregistered_cooking"), recipe(type)));
            check(classification.isEligible() && classification.entry().recipeTypeId().equals(expected),
                    "actual catalogue accepts unregistered simple output " + path);
            check(classification.entry().method().equals(CookingMethod.fromRecipeType(expected)),
                    "recipe retains its actual workstation identity " + path);
            var denied = new RecipeClassifier(EligibilityRules.builder().denyRecipeType(expected).build(), RegistryAccess.EMPTY);
            check(denied.classify(new net.minecraft.world.item.crafting.RecipeHolder<>(id("test:unregistered_cooking"), recipe(type))).verdict() == EligibilityRules.Verdict.EXCLUDED,
                    "type exclusions cannot be bypassed by fallback " + path);
        }
        for (String name : List.of("touhou_little_maid:altar_crafting", "kaleidoscope_tavern:barrel", "example:custom_cooking")) {
            check(id(name).equals(RecipeTypeIds.resolve(RecipeType.simple(id(name)))), "not a Cookery-only allowlist " + name);
        }
        check(!new RecipeClassifier(EligibilityRules.DEFAULT, RegistryAccess.EMPTY)
                .classify(new net.minecraft.world.item.crafting.RecipeHolder<>(id("test:unknown"), recipe(unknown))).isEligible(), "unverifiable type still rejected");
        check(BuiltInRegistries.RECIPE_TYPE.size() == registrySize, "resolution never mutates registry");
        verifyReaders();
        verifyHostDeclarations();
        System.out.println("RecipeTypeIdsTest: " + checks + " checks passed");
    }

    private static Recipe<?> recipe(RecipeType<?> type) {
        return (Recipe<?>) Proxy.newProxyInstance(Recipe.class.getClassLoader(), new Class<?>[]{Recipe.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getType" -> type;
                    case "getId" -> id("test:unregistered_cooking");
                    case "getResultItem" -> new ItemStack(Items.COOKED_BEEF);
                    case "getIngredients" -> net.minecraft.core.NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.BEEF));
                    case "getSerializer" -> net.minecraft.world.item.crafting.RecipeSerializer.SHAPELESS_RECIPE;
                    case "getGroup" -> "";
                    case "getToastSymbol" -> new ItemStack(Items.CRAFTING_TABLE);
                    case "isSpecial", "isIncomplete", "matches", "canCraftInDimensions" -> false;
                    default -> throw new UnsupportedOperationException(method.toString());
                });
    }

    private static void verifyReaders() throws Exception {
        for (String reader : List.of("recipe.RecipeClassifier", "tracking.KaleidoscopeProduction",
                "tracking.ProductionTracker", "tracking.RecipeWorkstationAudit", "progression.CookingSpeed", "tracking.YoukaiWorkstations")) {
            try (var input = RecipeTypeIdsTest.class.getResourceAsStream(
                    "/com/chi__you/cuisinejournal/" + reader.replace('.', '/') + ".class")) {
                check(input != null, "compiled reader present " + reader);
                ClassNode node = new ClassNode();
                new ClassReader(input).accept(node, 0);
                for (var method : node.methods) for (var instruction : method.instructions) {
                    if (instruction instanceof org.objectweb.asm.tree.FieldInsnNode field
                            && field.owner.equals("net/minecraft/core/registries/BuiltInRegistries"))
                        check(!field.name.equals("RECIPE_TYPE"), "reader must use shared identity resolver " + reader);
                }
            }
        }
    }

    private static void verifyHostDeclarations() throws Exception {
        String host = System.getenv("CUISINEJOURNAL_COOKERY_JAR");
        if (host == null || host.isBlank()) {
            System.out.println("RecipeTypeIdsTest: actual Cookery declaration check skipped (no host JAR supplied)");
            return;
        }
        check(Files.isRegularFile(Path.of(host)), "host JAR exists");
        try (ZipFile zip = new ZipFile(host)) {
            var entry = zip.getEntry("com/github/ysbbbbbb/kaleidoscopecookery/init/ModRecipes.class");
            check(entry != null, "actual Cookery registry declaration present");
            ClassNode node = new ClassNode();
            try (var input = zip.getInputStream(entry)) { new ClassReader(input).accept(node, 0); }
            int simple = 0;
            for (var method : node.methods) for (var instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call
                        && call.owner.equals("net/minecraft/world/item/crafting/RecipeType") && call.name.equals("simple")) simple++;
            }
            check(simple == 9, "actual Cookery 1.6 declares nine native simple types, found " + simple);
            System.out.println("RecipeTypeIdsTest: actual Cookery declares " + simple + " RecipeType.simple calls");
        }
    }

    private static ResourceLocation id(String name) { return ResourceLocation.parse(name); }
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        checks++;
    }
}
