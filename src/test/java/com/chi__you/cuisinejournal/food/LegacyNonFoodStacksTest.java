package com.chi__you.cuisinejournal.food;

import com.chi__you.cuisinejournal.culinary.MealStamp;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.function.BiPredicate;

/** Exercise native stack equality and the exact NBT of the reported legacy drops. */
public final class LegacyNonFoodStacksTest {
    private static final BiPredicate<ResourceLocation, ResourceLocation> MILL = (output, input) -> true;

    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        var boot = net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");
        boot.setAccessible(true);
        boot.setBoolean(null, true);
        net.minecraft.core.registries.BuiltInRegistries.bootStrap();
        run();
        if (Boolean.getBoolean("cuisinejournal.testMillstone")) verifyHost();
        System.out.println("LegacyNonFoodStacksTest passed");
    }

    public static void run() {
        var iron = legacy(Items.RAW_IRON, "minecraft:iron_ore");
        var deep = legacy(Items.RAW_IRON, "minecraft:deepslate_iron_ore");
        check(!ItemStack.isSameItemSameTags(iron, deep), "different old sources split stacks");
        check(clean(iron, MILL) && clean(deep, MILL), "both old iron variants repaired");
        check(ItemStack.isSameItemSameTags(iron, deep) && ItemStack.isSameItemSameTags(iron, new ItemStack(Items.RAW_IRON)), "native merge with either ore and mined iron");
        check(iron.getCount() == 3 && !clean(iron, MILL), "idempotent with count preserved");

        var inventory = new net.minecraft.world.entity.player.Inventory(null);
        inventory.setItem(0, new ItemStack(Items.RAW_IRON));
        check(inventory.add(iron) && inventory.add(deep) && inventory.getItem(0).getCount() == 7,
                "native inventory combines 1 mined plus 3 regular and 3 deep ore iron in slot 0");

        var named = legacy(Items.RAW_IRON, "minecraft:iron_ore");
        named.setHoverName(Component.literal("keepsake"));
        named.enchant(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING, 1);
        var expected = named.copy();
        CompoundTag expectedTag = expected.getTag();
        expectedTag.remove(MealStamp.ROOT);
        expectedTag.remove(IngredientProvenance.KEY);
        expectedTag.putLong("example:uid", 1234);
        expected.setTag(expectedTag);
        CompoundTag namedTag = named.getTag();
        namedTag.putLong("example:uid", 1234);
        named.setTag(namedTag);
        check(clean(named, MILL) && ItemStack.isSameItemSameTags(named, expected), "preserve custom name, enchantments and third-party data");
        check(!ItemStack.isSameItemSameTags(named, new ItemStack(Items.RAW_IRON)), "renamed or enchanted stacks still differ");

        var ambiguous = legacy(Items.RAW_IRON, "minecraft:deepslate_iron_ore");
        check(clean(ambiguous, (out, in) -> false) && hasSources(ambiguous), "unknown or changed host recipe retains source");
        var mixed = legacy(Items.COAL, "minecraft:coal_ore", "other:upstream");
        check(clean(mixed, MILL) && hasSources(mixed), "inherited/multiple sources retained");
        var wrongInput = legacy(Items.SMOOTH_STONE, "minecraft:potato");
        check(clean(wrongInput, MILL) && hasSources(wrongInput), "another producer retains provenance");
        var ingredient = legacy(Items.WHEAT, "minecraft:wheat_seeds");
        check(clean(ingredient, MILL) && hasSources(ingredient), "non-food cooking ingredient retains provenance");
        var sourcesOnly = ingredient.copy();
        check(!clean(sourcesOnly, MILL) && ItemStack.isSameItemSameTags(ingredient, sourcesOnly), "sources alone do not establish legacy origin");
        var sample = legacy(Items.RAW_IRON, "minecraft:iron_ore");
        sample.getOrCreateTag().putBoolean(CuisineFoodQuality.QUALITY_SAMPLE, true);
        check(clean(sample, MILL) && hasSources(sample) && !sample.getTag().contains(CuisineFoodQuality.QUALITY_SAMPLE), "remove non-food sample, retain ambiguous provenance");
        for (Item actualFood : new Item[]{Items.APPLE, Items.CAKE}) {
            var food = legacy(actualFood, "other:ingredient");
            var before = food.copy();
            check(!LegacyNonFoodStacks.normalize(food, MILL) && ItemStack.isSameItemSameTags(food, before), "retain edible and placed foods through the shared food classifier");
        }
        var early = legacy(Items.COAL, "minecraft:coal_ore");
        var before = early.copy();
        check(!LegacyNonFoodStacks.clean(null, early) && ItemStack.isSameItemSameTags(early, before), "no server player, no destructive migration");
    }

    // Optional fixture against the same real mill recipe class and output ABI as the active lookup.
    private static void verifyHost() throws Exception {
        var type = Class.forName("com.github.ysbbbbbb.kaleidoscopecookery.crafting.recipe.MillstoneRecipe");
        var result = Class.forName("com.github.ysbbbbbb.kaleidoscopecookery.crafting.output.RandomOutput")
                .getConstructor(ItemStack.class, float.class).newInstance(new ItemStack(Items.RAW_IRON, 3), 1f);
        var ingredient = net.minecraft.world.item.crafting.Ingredient.of(Items.DEEPSLATE_IRON_ORE);
        var id = ResourceLocation.parse("kaleidoscope_cookery:millstone/raw_iron_from_deepslate_iron_ore");
        var holder = (net.minecraft.world.item.crafting.Recipe<?>) type.getConstructor(ResourceLocation.class, ingredient.getClass(), java.util.List.class)
                .newInstance(id, ingredient, java.util.List.of(result));
        var access = net.minecraft.core.RegistryAccess.EMPTY;
        var deep = legacy(Items.RAW_IRON, "minecraft:deepslate_iron_ore");
        var differentInput = legacy(Items.RAW_IRON, "minecraft:iron_ore");
        BiPredicate<ResourceLocation, ResourceLocation> witness = (out, in) ->
                !IngredientProvenance.acceptsProcessedOutput(deep) && LegacyNonFoodStacks.matchesMillstone(holder, access, out, in);
        check(clean(deep, witness) && ItemStack.isSameItemSameTags(deep, new ItemStack(Items.RAW_IRON)), "real mill recipe admits exact ordinary output");
        check(clean(differentInput, witness) && hasSources(differentInput), "changed mill recipe cannot erase unmatched source");
        System.out.println("Legacy millstone recipe checks passed");
    }

    private static ItemStack legacy(Item item, String... sources) {
        var stack = new ItemStack(item, 3);
        var tag = new CompoundTag();
        var stamp = new CompoundTag();
        stamp.putInt("stars", 2);
        stamp.putInt("starCap", 5);
        tag.put(MealStamp.ROOT, stamp);
        var list = new ListTag();
        for (String source : sources) list.add(StringTag.valueOf(source));
        tag.put(IngredientProvenance.KEY, list);
        stack.setTag(tag);
        return stack;
    }

    private static boolean hasSources(ItemStack stack) {
        var data = stack.getTag();
        return data != null && data.contains(IngredientProvenance.KEY) && !data.contains(MealStamp.ROOT);
    }

    private static boolean clean(ItemStack stack, BiPredicate<ResourceLocation, ResourceLocation> recipe) {
        return LegacyNonFoodStacks.normalize(stack, recipe);
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
}
