package com.chi__you.cuisinejournal.food;

import com.chi__you.cuisinejournal.culinary.MealStamp;
import com.chi__you.cuisinejournal.recipe.CulinaryRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Catalogue membership alone does not turn a harvested ingredient into a crafted dish. */
public final class CuisineFoodQuality {
    public static final String QUALITY_SAMPLE="cuisinejournal:quality_sample";
    private CuisineFoodQuality() {}
    public static boolean craftable(ResourceLocation item) {
        if (CuisineFoodRuntime.isClientThread()) {
            return ClientFoodRuleView.current().craftable(item);
        }
        return !CulinaryRegistries.current().preparationRecipes(item).isEmpty();
    }
    private static final ThreadLocal<ItemStack> FOOD_PROBE = new ThreadLocal<>();
    private static final MealStamp NATURAL_QUALITY = new MealStamp(5, false, 5, null, "");

    public static boolean probingFood(ItemStack stack) {
        return FOOD_PROBE.get() == stack;
    }

    /** Includes foods consumed by serving a placed dish, and stack-specific drink variants. */
    public static boolean food(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (PlacedFoodConsumption.servesFood(stack)) return true;
        ItemStack previous = FOOD_PROBE.get();
        if (stack == previous) return false;
        FOOD_PROBE.set(stack);
        try {
            return CuisineEdibility.isEdible(stack);
        } finally {
            if (previous == null) FOOD_PROBE.remove();
            else FOOD_PROBE.set(previous);
        }
    }

    public static boolean craftableFood(ItemStack stack) {
        var source = CuisineAlcohol.sourceId(stack);
        return craftable(source == null ? BuiltInRegistries.ITEM.getKey(stack.getItem()) : source);
    }

    public static boolean rated(ItemStack stack) {
        return food(stack) && craftableFood(stack);
    }

    /** A calculation value only. Never persist or display the natural-food default. */
    public static MealStamp calculationStampForFood(ItemStack stack) {
        return craftableFood(stack) ? MealStamp.readForFood(stack) : NATURAL_QUALITY;
    }

    public static int stars(boolean craftable, MealStamp stamp) {
        return craftable ? stamp == null ? 0 : stamp.effectiveStars() : NATURAL_QUALITY.stars();
    }

    /** Non-foods have no quality. Only actual foods have values in the range 0..5. */
    public static int stars(ItemStack stack) {
        if (!food(stack)) return -1;
        if (!craftableFood(stack)) return NATURAL_QUALITY.stars();
        if (!CuisineGameplayRules.starsEnabled()) return 2;
        if (isQualitySample(stack)) return MealStamp.read(stack).effectiveStars();
        int letsDoStars = LetsDoFood.stars(stack);
        if (letsDoStars >= 0) return letsDoStars;
        int hostStars = KaleidoscopeFood.stars(stack);
        if (hostStars >= 0) return hostStars;
        return stars(true, MealStamp.readForFood(stack));
    }
    public static boolean isQualitySample(ItemStack stack) {
        return com.chi__you.cuisinejournal.data.StackData.has(stack)&&com.chi__you.cuisinejournal.data.StackData.read(stack).getBoolean(QUALITY_SAMPLE)&&MealStamp.read(stack)!=null;
    }
    public static void markQualitySample(ItemStack stack,int stars,boolean perfect,java.util.UUID cook,String name) {
        if (!rated(stack)) return;
        new MealStamp(stars,perfect,5,cook,name).write(stack);
        com.chi__you.cuisinejournal.data.StackData.putBoolean(stack,QUALITY_SAMPLE,true);
    }
    public static MealStamp editedStamp(MealStamp previous,int stars,Boolean perfect) {
        return new MealStamp(stars,perfect==null?previous!=null&&previous.perfect():perfect,5,
                previous==null?null:previous.cookId(),previous==null?"":previous.cookName());
    }
}
