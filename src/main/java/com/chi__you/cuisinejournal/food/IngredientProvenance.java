package com.chi__you.cuisinejournal.food;

import com.chi__you.cuisinejournal.recipe.IngredientCatalogue;
import com.chi__you.cuisinejournal.recipe.IngredientCatalogueConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Actual ingredient snapshots shared by every host, independent of quality and production state. */
public final class IngredientProvenance {
    public static final String KEY="cuisinejournal:ingredient_sources";
    private static final TagKey<Item> PROCESSING_INGREDIENTS = TagKey.create(Registries.ITEM,
            ResourceLocation.parse("cuisinejournal:processing_ingredients"));
    private IngredientProvenance() {}

    /** A mixed-use machine can make ordinary materials as well as culinary ingredients. */
    public static boolean acceptsProcessedOutput(ItemStack output) {
        if (output.isEmpty()) return false;
        if (CuisineFoodQuality.food(output)) return true;
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(output.getItem());
        var config = IngredientCatalogueConfig.current();
        if (config.excluded(item)) return false;
        if (output.is(PROCESSING_INGREDIENTS) || IngredientCatalogue.flavor(item) != null
                || !IngredientCatalogue.types(item).equals(List.of(IngredientCatalogue.OTHER))) return true;
        var tags = output.getTags().map(TagKey::location).filter(tag -> !config.excludedTag(tag)).toList();
        return IngredientCatalogue.tagFlavor(tags) != null || !config.tagTypeOverride(tags).isEmpty();
    }

    public static List<String> sources(ItemStack stack) {
        if(!com.chi__you.cuisinejournal.data.StackData.has(stack)||!com.chi__you.cuisinejournal.data.StackData.read(stack).contains(KEY,9))return null;
        List<String> result=new ArrayList<>();var list=com.chi__you.cuisinejournal.data.StackData.read(stack).getList(KEY,8);
        for(int i=0;i<Math.min(list.size(),128);i++){
            String value=list.getString(i);if(ResourceLocation.tryParse(value.startsWith("#")?value.substring(1):value)!=null)result.add(value);
        }
        return List.copyOf(result);
    }
    public static void sources(ItemStack output,Collection<ItemStack> inputs) {
        Set<String> sources=new LinkedHashSet<>();
        for(ItemStack stack:inputs)if(!stack.isEmpty()){
            sources.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            var binding=com.chi__you.cuisinejournal.recipe.IngredientCatalogueConfig.current().flavor(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            if(binding==null||!binding.source()){
                var upstream=sources(stack);
                sources.addAll(upstream==null?CuisineFlavorEffects.sourcesFor(BuiltInRegistries.ITEM.getKey(stack.getItem())):upstream);
            }
        }
        ListTag list=new ListTag();sources.stream().limit(128).forEach(id->list.add(net.minecraft.nbt.StringTag.valueOf(id)));
        com.chi__you.cuisinejournal.data.StackData.put(output,KEY,list);
    }
}
