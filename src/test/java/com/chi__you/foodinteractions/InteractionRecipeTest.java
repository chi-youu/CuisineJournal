package com.chi__you.foodinteractions;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Rules and native display recipe documents are tested independently of mod block registration. */
public final class InteractionRecipeTest {
    private static int checks;
    public static void main(String[] args) {
        var block = id("test:feast");
        var output = id("test:soup");
        var input = JsonParser.parseString("{\"item\":\"test:cup\"}").getAsJsonObject();
        var display = new InteractionDisplay(block, block, input, output, 1, Map.of("servings", "3"), "serving", "fixture");
        var json = display.json();
        check(json.get("type").getAsString().equals("food_interaction_recipes:block_interaction"), "uses native block interaction recipe type");
        check(!json.get("empty_hand").getAsBoolean(), "container recipe is not empty-hand");
        check(display.actionType() == InteractionDisplay.ActionType.SERVING, "container serving maps to SERVING action");
        check(display.statusHint().isEmpty(), "ordinary feast hides internal servings state from tooltip");
        check(json.getAsJsonObject("input").get("item").getAsString().equals("test:cup"), "container is not forced to vanilla bowl");
        check(json.getAsJsonObject("state").get("servings").getAsString().equals("3"), "display preserves block state for 3D rendering");
        check(json.get("output").getAsString().equals("test:soup"), "exposes actual output item");
        json.getAsJsonObject("input").addProperty("item", "test:changed");
        check(input.get("item").getAsString().equals("test:cup"), "serialization cannot mutate shared input");
        check(!InteractionRules.shouldGenerate(output, Set.of(output), true), "existing crafting/cutting recipe suppresses extra display");
        check(InteractionRules.shouldGenerate(output, Set.of(), true), "removing existing recipe allows missing path to appear");
        check(!InteractionRules.shouldGenerate(output, Set.of(), false), "explicit exclusion wins over missing recipe");
        var same = new InteractionDisplay(block, block, input, output, 1, Map.of("servings", "3"), "serving", "another explanation");
        check(display.recipeId().equals(same.recipeId()), "identity does not change with report wording or reload");
        var alternate = new InteractionDisplay(block, block, input, id("test:another_food"), 1, Map.of("servings", "2"), "serving", "fixture");
        check(!display.recipeId().equals(alternate.recipeId()), "different output/state cannot collide");
        var base = file("test:a", "{\"blocks\":[{\"block\":\"test:feast\",\"enabled\":false}]}");
        var override = file("test:z", "{\"blocks\":[{\"block\":\"test:feast\",\"output\":\"test:soup\",\"input\":{\"item\":\"test:cup\"}}]}");
        var resolved = InteractionRules.resolve(List.of(override, base), mod -> true);
        check(resolved.blocks().get(block).has("output") && !resolved.blocks().get(block).has("enabled"), "later rule replaces earlier exclusion deterministically");
        var absent = file("test:optional", "{\"required_mods\":[\"missing\"],\"blocks\":[{\"block\":\"test:other\",\"enabled\":false}]}");
        check(InteractionRules.resolve(List.of(absent), mod -> false).blocks().isEmpty(), "missing optional mod skips file");
        var malformed = file("test:bad", "{\"blocks\":[{\"block\":\"test:feast\"},{\"block\":\"invalid id\"}]}");
        var bad = InteractionRules.resolve(List.of(malformed), mod -> true);
        check(bad.blocks().isEmpty() && bad.problems().size() == 1, "bad file cannot apply half its overrides");
        check(InteractionRules.resolve(List.of(), mod -> true).blocks().isEmpty(), "removed rules leave no persistent state");

        var tools = JsonParser.parseString("[{\"item\":\"minecraft:iron_axe\"},{\"item\":\"minecraft:diamond_axe\"}]");
        var cut = new InteractionDisplay(block, block, tools, output, 1, Map.of("bites", "0"), "cutting", "fixture");
        check(cut.actionType() == InteractionDisplay.ActionType.CUTTING, "tool cutting maps to CUTTING action");
        check(cut.statusHint().isEmpty(), "bites=0 is render-only and hidden from tooltip");
        var serializedTools = cut.json().getAsJsonArray("input");
        check(serializedTools.size() == 2, "multiple tools remain alternatives in input array");
        check(!cut.json().toString().contains("forge:compound"), "Forge compound serializer is never directly referenced");
        serializedTools.remove(0);
        check(tools.getAsJsonArray().size() == 2, "tool serialization preserves original alternatives");

        var bamboo = new InteractionDisplay(id("trailandtales_delight:bamboo_tube_rice_block"), block, input, output, 1,
                Map.of("servings", "4", "open", "true"), "serving", "verified open bamboo");
        check(InteractionDisplay.STATUS_OPEN_LID.equals(bamboo.statusHint()), "bamboo serving exposes clean open_lid status");
        check(bamboo.json().get("status_hint").getAsString().equals("open_lid"), "open_lid status serializes cleanly");

        var emptyHand = new InteractionDisplay(id("netherexp:nether_pizza"), null,
                JsonParser.parseString("{\"item\":\"minecraft:air\"}"), id("netherexp:nether_pizza_slice"), 1,
                Map.of("slices", "4"), "cutting", "fixture");
        check(emptyHand.emptyHand(), "minecraft:air input is recognized as empty hand");
        check(emptyHand.actionType() == InteractionDisplay.ActionType.EMPTY_HAND, "tool-free pizza maps to EMPTY_HAND action");
        check(emptyHand.statusHint().isEmpty(), "slices=4 is render-only and hidden from tooltip");
        check(emptyHand.json().get("empty_hand").getAsBoolean(), "empty hand serializes cleanly");

        var anyHand = new InteractionDisplay(block, block,
                JsonParser.parseString("{\"type\":\"lychee:always_true\"}"), output, 1, Map.of(), "serving", "fixture");
        check(anyHand.emptyHand() && anyHand.actionType() == InteractionDisplay.ActionType.EMPTY_HAND,
                "legacy always_true input also maps cleanly to EMPTY_HAND");

        var cosmic = new InteractionDisplay(id("enigmaticlegacy:cosmic_cake"), null,
                JsonParser.parseString("{\"item\":\"enigmaticdelicacy:etherium_machete\"}"),
                id("enigmaticdelicacy:cosmic_cake_slice"), 1, Map.of("bites", "0"), "cutting", "fixture");
        check(cosmic.json().getAsJsonObject("input").get("item").getAsString().equals("enigmaticdelicacy:etherium_machete"),
                "cosmic cake never substitutes arbitrary knives for required machete");

        var tags = JsonParser.parseString("[{\"tag\":\"farmersdelight:tools/knives\"},{\"tag\":\"forge:tools/knives\"}]");
        var cake = new InteractionDisplay(block, null, tags, output, 1, Map.of("bites", "0"), "cutting", "fixture");
        check(cake.json().getAsJsonArray("input").size() == 2, "common cake accepts either host knife tag");

        var freezing = new InteractionDisplay(id("trailandtales_delight:ice_bucket"), id("trailandtales_delight:rice_ice_cream_mix"),
                JsonParser.parseString("{\"item\":\"trailandtales_delight:rice_ice_cream_mix\"}"),
                id("trailandtales_delight:bucket_rice_ice_cream"), 1, Map.of("covered", "false", "ice_cream_type", "0"), "freezing", "verified random ticks");
        check(freezing.actionType() == InteractionDisplay.ActionType.FREEZING, "freezing maps to FREEZING hourglass action");
        check(freezing.statusHint().isEmpty(), "freezing does not falsely claim open_lid status");
        check(freezing.recipeId().getPath().startsWith("freezing/trailandtales_delight/ice_bucket/"), "freezing identity separate from serving");
        check(freezing.json().getAsJsonObject("input").get("item").getAsString().endsWith("rice_ice_cream_mix"), "freezing hand input is the mix");
        check(freezing.json().get("output").getAsString().endsWith("bucket_rice_ice_cream"), "freezing display yields frozen bucket");

        var iceServing = new InteractionDisplay(id("trailandtales_delight:bucket_rice_ice_cream"), null, input, output, 1,
                Map.of("covered", "false", "servings", "4"), "serving", "verified open lid");
        check(InteractionDisplay.STATUS_OPEN_LID.equals(iceServing.statusHint()), "ice cream serving exposes open_lid status");

        var cheese = new InteractionDisplay(id("vintagedelight:cheese_mold"), null,
                JsonParser.parseString("{\"item\":\"minecraft:air\"}"), id("vintagedelight:cheese_wheel"), 1,
                Map.of("level", "5"), "serving", "mature cheese");
        check(InteractionDisplay.STATUS_MATURE.equals(cheese.statusHint()), "cheese mold level=5 exposes mature status");

        var multiStage = display.withStatusHint("servings:1");
        check("servings:1".equals(multiStage.statusHint()), "multi-output feast can carry explicit remaining servings status");

        System.out.println("InteractionRecipeTest: " + checks + " checks passed");
    }
    private static ResourceLocation id(String raw) { return ResourceLocation.parse(raw); }
    private static InteractionRules.File file(String id, String json) { return new InteractionRules.File(id(id), JsonParser.parseString(json).getAsJsonObject()); }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }
}
