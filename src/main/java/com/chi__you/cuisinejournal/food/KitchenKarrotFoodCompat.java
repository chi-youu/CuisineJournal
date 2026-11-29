package com.chi__you.cuisinejournal.food;

import com.chi__you.cuisinejournal.compat.HostReflection;

import com.chi__you.cuisinejournal.compat.HostClasses;
import net.minecraft.world.item.*;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.effect.MobEffectInstance;
import java.util.*;

/** Native cocktail components select recipe nutrition and carry the actual applied effects. */
public final class KitchenKarrotFoodCompat {
    private KitchenKarrotFoodCompat() {}

    private static Object property(ItemStack stack){
        if(!HostClasses.matches(stack.getItem(),"io.github.tt432.kitchenkarrot.item.CocktailItem"))return null;
        var type=net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                net.minecraft.resources.ResourceLocation.parse("kitchenkarrot:cocktail"));
        return type==null?null:stack.get(type);
    }
    private static Object cocktail(ItemStack stack){
        Object raw=HostReflection.invoke(property(stack),"id");
        if(!(raw instanceof net.minecraft.resources.ResourceLocation id))return null;
        if(CuisineFoodRuntime.isClientThread())return ClientFoodRuleView.current().recipe(id);
        var server=com.chi__you.cuisinejournal.CuisineJournalServer.server();
        return server==null?null:server.getRecipeManager().byKey(id).map(net.minecraft.world.item.crafting.RecipeHolder::value).orElse(null);
    }

    public static FoodProperties properties(ItemStack stack, FoodProperties original) {
        Object content=HostReflection.invoke(cocktail(stack),"getContent");
        if(content!=null){Object n=HostReflection.invoke(content,"hunger"),s=HostReflection.invoke(content,"saturation");
            if(n instanceof Number nutrition&&s instanceof Number saturation){
                var base=original==null?new FoodProperties.Builder().alwaysEdible().build():original;
                return FoodPropertiesAccess.nutrition(base,nutrition.intValue(),saturation.floatValue());
            }}
        return original;
    }

    public static List<MobEffectInstance> effects(ItemStack stack) {
        List<MobEffectInstance> result=new ArrayList<>();
        Object raw=HostReflection.invoke(property(stack),"effectStack");
        if(raw instanceof List<?> list)for(var entry:list){Object effect=HostReflection.invoke(entry,"get");if(effect instanceof MobEffectInstance value)result.add(new MobEffectInstance(value));}
        return List.copyOf(result);
    }
}

