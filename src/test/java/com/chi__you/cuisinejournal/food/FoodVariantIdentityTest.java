package com.chi__you.cuisinejournal.food;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class FoodVariantIdentityTest {
    public static void main(String[] args) throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var original=new ItemStack(Items.APPLE);var result=original.copy();
        com.chi__you.cuisinejournal.data.StackData.putInt(original,KaleidoscopeFood.QUALITY,1);
        com.chi__you.cuisinejournal.data.StackData.putInt(original,LetsDoFood.BEER_QUALITY,3);
        com.chi__you.cuisinejournal.data.StackData.putString(original,FoodVariantIdentity.PENDING_PRODUCTION,"pending");
        com.chi__you.cuisinejournal.data.StackData.putString(original,IngredientProvenance.KEY,"sources");
        FoodVariantIdentity.copyKeys(original,result,FoodVariantIdentity.CLAIMED_RESULT);
        check(com.chi__you.cuisinejournal.data.StackData.read(result).getInt(KaleidoscopeFood.QUALITY)==1&&com.chi__you.cuisinejournal.data.StackData.read(result).getInt(LetsDoFood.BEER_QUALITY)==3,
                "claimed output inherits known host grades");
        check(!com.chi__you.cuisinejournal.data.StackData.read(result).contains(FoodVariantIdentity.PENDING_PRODUCTION),"claimed output does not clone pending credit");
        var serving=new ItemStack(Items.APPLE);
        FoodVariantIdentity.copyKeys(original,serving,FoodVariantIdentity.PLATE_SERVING);
        check(!com.chi__you.cuisinejournal.data.StackData.read(serving).contains(LetsDoFood.BEER_QUALITY),"plate policy does not indiscriminately clone all host data");
        check(!FoodVariantIdentity.sameProduct(original,new ItemStack(Items.APPLE),FoodVariantIdentity.PRODUCTION_BOOKKEEPING),
                "native grade remains part of product equality");
        var stone = new ItemStack(Items.SMOOTH_STONE);
        FoodVariantIdentity.copyKeys(original, stone, FoodVariantIdentity.PLATE_SERVING);
        FoodVariantIdentity.copyKeys(original, stone, FoodVariantIdentity.CLAIMED_RESULT);
        check(ItemStack.isSameItemSameComponents(stone, new ItemStack(Items.SMOOTH_STONE)),
                "serving and claim adapters must leave ordinary outputs exactly stackable");
        var same=original.copy();com.chi__you.cuisinejournal.data.StackData.read(same).putString(FoodVariantIdentity.PENDING_PRODUCTION,"different claim");
        check(FoodVariantIdentity.sameProduct(original,same,FoodVariantIdentity.PRODUCTION_BOOKKEEPING),
                "bookkeeping differences do not masquerade as new native products");
        System.out.println("FoodVariantIdentityTest: claimed/plate/pending/equality policy distinctions passed");
    }
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
}
