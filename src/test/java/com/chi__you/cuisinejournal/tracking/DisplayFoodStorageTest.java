package com.chi__you.cuisinejournal.tracking;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.*;
import java.util.*;

public final class DisplayFoodStorageTest {
    private static int checks;
    public static void main(String[] args)throws Exception{
        SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        ItemStack low=food(1),high=food(4),plain=new ItemStack(Items.BREAD);
        var servings=List.of(low,high);
        var last=PlacedFoodVariants.preview(List.of(plain),servings,low,false,stack->false);
        check(last.size()==1&&stars(last.get(0))==4,"single take uses last insertion's identity");
        var all=PlacedFoodVariants.preview(List.of(new ItemStack(Items.BREAD,2)),servings,low,false,stack->false);
        check(all.size()==2&&stars(all.get(0))==4&&stars(all.get(1))==1,"whole plate separates incompatible qualities");
        var drops=PlacedFoodVariants.preview(List.of(new ItemStack(Items.BOWL),new ItemStack(Items.BREAD,2)),servings,low,false,stack->false);
        check(!com.chi__you.cuisinejournal.data.StackData.has(drops.get(0))&&stars(drops.get(1))==4&&stars(drops.get(2))==1,"plate item never consumes a stored food identity");
        var same=PlacedFoodVariants.preview(List.of(new ItemStack(Items.BREAD,2)),List.of(high,high),high,false,stack->false);
        check(same.size()==1&&same.get(0).getCount()==2,"identical servings may merge without changing count");
        var rows=new net.minecraft.nbt.ListTag();for(var item:servings)rows.add(item.save(com.chi__you.cuisinejournal.PortTestRegistries.current()));
        check(stars(ItemStack.parseOptional(com.chi__you.cuisinejournal.PortTestRegistries.current(),rows.getCompound(0)))==1&&stars(ItemStack.parseOptional(com.chi__you.cuisinejournal.PortTestRegistries.current(),rows.getCompound(1)))==4,"decorative block payload preserves ordered physical servings after save/load");
        check(!com.chi__you.cuisinejournal.data.StackData.has(plain)&&stars(low)==1&&stars(high)==4,"drop preview cannot mutate stored or native templates");
        var named=new ItemStack(Items.BREAD);
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Stored name without custom NBT"));
        var namedBefore=named.copy();
        var namedDrop=PlacedFoodVariants.preview(List.of(plain),List.of(named),named,false,stack->false).getFirst();
        check(ItemStack.isSameItemSameComponents(named,namedDrop),"decorative storage preserves non-NBT components even without custom data");
        var componentFood=high.copy();
        componentFood.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Complete component serving"));
        componentFood.set(net.minecraft.core.component.DataComponents.FOOD,new net.minecraft.world.food.FoodProperties.Builder().nutrition(11).saturationModifier(.4F).alwaysEdible().build());
        var componentBefore=componentFood.copy();
        var componentDrop=PlacedFoodVariants.preview(List.of(plain),List.of(componentFood),componentFood,false,stack->false).getFirst();
        check(ItemStack.isSameItemSameComponents(componentFood,componentDrop),"decorative storage restores quality, custom name and native food component together");
        var nativeOverride=new ItemStack(Items.BREAD);
        nativeOverride.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Native serving override"));
        var override=PlacedFoodVariants.preview(List.of(nativeOverride),List.of(componentFood),componentFood,false,stack->false).getFirst();
        check(override.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME).equals(nativeOverride.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME))&&stars(override)==4,"explicit native serving components still override the stored template");
        check(ItemStack.isSameItemSameComponents(named,namedBefore)&&ItemStack.isSameItemSameComponents(componentFood,componentBefore),"full component restoration leaves stored source items immutable");
        System.out.println("DisplayFoodStorageTest: "+checks+" checks passed");
    }
    private static ItemStack food(int stars){var item=new ItemStack(Items.BREAD);com.chi__you.cuisinejournal.data.StackData.putInt(item,"test:stars",stars);return item;}
    private static int stars(ItemStack item){return com.chi__you.cuisinejournal.data.StackData.has(item)?com.chi__you.cuisinejournal.data.StackData.read(item).getInt("test:stars"):0;}
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);checks++;}
}
