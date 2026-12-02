package com.chi__you.cuisinejournal.client.tooltip;

import com.chi__you.cuisinejournal.food.CuisineGameplayRules;
import com.chi__you.cuisinejournal.food.tooltip.FoodTooltipComponent;
import com.chi__you.cuisinejournal.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.List;

/** Obscure owns nutrition tooltips when installed; otherwise this row owns them. */
public final class NutritionTooltip {
    public static final String MARKER = "cuisinejournal:nutrition";
    public static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath("cuisinejournal", "nutrition");
    private NutritionTooltip() {}

    public static FoodTooltipComponent.NutritionRow row(ItemStack stack) {
        if (!com.chi__you.cuisinejournal.client.journal.JournalText.canConsumeInHand(stack)
                || !useOwnTooltip(CuisineGameplayRules.nutritionDisplayEnabled(),
                Services.PLATFORM.isModLoaded("obscure_api"))) return null;
        var properties = stack.getFoodProperties(Minecraft.getInstance().player);
        if (properties == null || !hasValues(properties.nutrition(), com.chi__you.cuisinejournal.food.FoodPropertiesAccess.modifier(properties))) return null;
        return new FoodTooltipComponent.NutritionRow(properties.nutrition(), com.chi__you.cuisinejournal.food.FoodPropertiesAccess.modifier(properties));
    }

    public static boolean useOwnTooltip(boolean enabled, boolean obscureInstalled) {
        return enabled && !obscureInstalled;
    }

    public static void append(ItemStack stack, List<Component> lines) {
        if (row(stack) == null) return;
        lines.add(MasteryTooltip.afterHeader(lines), Component.empty().withStyle(style -> style.withInsertion(MARKER)));
    }

    public static String saturationText(float modifier) {
        return (int)(Math.max(0, Float.isFinite(modifier) ? modifier : 0) * 100F) + "%";
    }

    public static boolean hasValues(int nutrition, float modifier) {
        return nutrition > 0 || Float.isFinite(modifier) && modifier > 0;
    }

    /** Same 12px icon advance, 11px bitmap height and ascent 9 as Obscure's food row. */
    public static Component format(int nutrition, float modifier) {
        var line = Component.empty();
        if (nutrition > 0) line.append("\uE100\uE102" + nutrition);
        if (Float.isFinite(modifier) && modifier > 0) line.append("\uE101" + saturationText(modifier));
        return line.withStyle(style -> style.withFont(FONT).withColor(0xFFFFFF));
    }
}
