package com.chi__you.cuisinejournal.data;

import com.chi__you.cuisinejournal.culinary.MealStamp;
import com.chi__you.cuisinejournal.food.CuisineFoodEntry;
import com.chi__you.cuisinejournal.food.FoodPropertiesAccess;
import com.chi__you.cuisinejournal.food.FoodVariantIdentity;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Real component copies, persistence and connection codec; not an ASM-only assertion. */
public final class StackComponentsTest {
    private static int checks;
    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        ItemStack food = new ItemStack(Items.COOKED_BEEF, 4);
        var stamp = new MealStamp(3, true, 5, UUID.randomUUID(), "Cook");
        stamp.write(food);
        food.set(DataComponents.CUSTOM_NAME, Component.literal("Named meal"));
        var original = food.copy();
        CompoundTag copy = StackData.read(food);
        copy.remove(MealStamp.ROOT);
        check(stamp.equals(MealStamp.read(food)), "Reading custom data must not expose a mutable backing tag");
        var fork = food.copy();
        StackData.remove(fork, MealStamp.ROOT);
        check(MealStamp.read(fork) == null, "Remove must update the component");
        check(stamp.equals(MealStamp.read(food)), "Editing copy must not alter original");
        check(food.getCount() == 4, "Metadata writes must preserve count");
        check(ItemStack.isSameItemSameComponents(original, food), "Reads do not alter equality");
        check(FoodVariantIdentity.sameProduct(food, fork, Set.of(MealStamp.ROOT)), "Only ignored bookkeeping may differ");
        fork.set(DataComponents.CUSTOM_NAME, Component.literal("Other meal"));
        check(!FoodVariantIdentity.sameProduct(food, fork, Set.of(MealStamp.ROOT)), "Non-custom-data component differences remain product differences");
        check(!FoodVariantIdentity.variant(food).equals(FoodVariantIdentity.variant(fork)),"Host query keys include non-custom-data components");
        check(FoodVariantIdentity.variant(food).equals(FoodVariantIdentity.variant(food.copyWithCount(1))),"Variant query identity is independent of stack count");
        var orderA=new ItemStack(Items.APPLE);var orderB=new ItemStack(Items.APPLE);
        var a=new CompoundTag();a.putString("first","a");a.putString("second","b");
        var b=new CompoundTag();b.putString("second","b");b.putString("first","a");
        StackData.replace(orderA,a);StackData.replace(orderB,b);
        check(FoodVariantIdentity.variant(orderA).equals(FoodVariantIdentity.variant(orderB)),"Equivalent compound key insertion order cannot change the query digest");
        check(FoodVariantIdentity.variant(food).matches("[0-9a-f]{64}"),"Full component query identity stays bounded");
        var serving = new ItemStack(Items.COOKED_BEEF);
        StackData.putInt(serving, "cuisinejournal:serving_count", 1);
        StackData.inherit(food, serving);
        check(stamp.equals(MealStamp.read(serving)), "Stored serving inherits quality");
        check(serving.get(DataComponents.CUSTOM_NAME).equals(food.get(DataComponents.CUSTOM_NAME)), "Stored serving inherits name component");
        check(StackData.read(serving).getInt("cuisinejournal:serving_count") == 1, "Serving-specific data overrides survive component inheritance");
        var entry = new CuisineFoodEntry(food, 100, 1);
        var restored = CuisineFoodEntry.read(entry.save(registries), registries);
        check(restored != null && restored.stack().getCount() == 1, "Food state restores one serving");
        check(stamp.equals(MealStamp.read(restored.stack())), "Food state retains complete quality stamp");
        check(food.get(DataComponents.CUSTOM_NAME).equals(restored.stack().get(DataComponents.CUSTOM_NAME)), "Food state retains non-custom-data components");
        var buffer = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), registries);
        try {
            com.chi__you.cuisinejournal.network.PacketStacks.write(buffer, food);
            var decoded = com.chi__you.cuisinejournal.network.PacketStacks.read(buffer);
            check(decoded.getCount() == 4 && ItemStack.isSameItemSameComponents(food, decoded), "Network codec retains components and count");
            check(!buffer.isReadable(), "Network codec consumes the complete item");
        } finally { buffer.release(); }
        FoodProperties base = new FoodProperties.Builder().nutrition(8).saturationModifier(.8F).build();
        check(Math.abs(FoodPropertiesAccess.modifier(base) - .8F) < .0001F, "Absolute saturation converts to original coefficient");
        FoodProperties enhanced = FoodPropertiesAccess.nutrition(base, 12, .96F);
        check(enhanced.nutrition() == 12 && Math.abs(enhanced.saturation() - 23.04F) < .0001F, "Quality formula converts back exactly once");
        check(enhanced.eatSeconds() == base.eatSeconds() && enhanced.usingConvertsTo().equals(base.usingConvertsTo()), "Nutrition copy retains consume timing and container");
        nativeBufferMerge();
        System.out.println("StackComponentsTest: " + checks + " checks passed");
    }
    private static void nativeBufferMerge(){
        var raw=new ItemStack(Items.COOKED_BEEF);StackData.putInt(raw,"host:grade",2);
        raw.set(DataComponents.CUSTOM_NAME,Component.literal("Native output"));
        var before=raw.copy();var existing=raw.copyWithCount(2);
        com.chi__you.cuisinejournal.food.IngredientProvenance.sources(existing,java.util.List.of(new ItemStack(Items.APPLE)));
        var merged=com.chi__you.cuisinejournal.tracking.ItemRecipeWorkstations.nativeMergeOutput(raw,existing);
        check(merged.getCount()==1&&ItemStack.isSameItemSameComponents(merged,existing),"Native output merges despite journal-only buffer bookkeeping");
        check(ItemStack.isSameItemSameComponents(raw,before)&&!StackData.read(raw).contains(com.chi__you.cuisinejournal.food.IngredientProvenance.KEY),"Merge never mutates the native recipe result");
        check(StackData.read(merged).getInt("host:grade")==2&&merged.get(DataComponents.CUSTOM_NAME).equals(before.get(DataComponents.CUSTOM_NAME)),"Native host data and non-custom-data components stay exact");
        var different=raw.copy();StackData.putInt(different,"host:grade",3);
        check(com.chi__you.cuisinejournal.tracking.ItemRecipeWorkstations.nativeMergeOutput(different,existing)==different,"Different native grades never become equivalent merely to force stacking");
        different=raw.copy();different.set(DataComponents.CUSTOM_NAME,Component.literal("Other native output"));
        check(com.chi__you.cuisinejournal.tracking.ItemRecipeWorkstations.nativeMergeOutput(different,existing)==different,"Different native components remain a native stacking rejection");
        check(com.chi__you.cuisinejournal.tracking.ItemRecipeWorkstations.nativeMergeOutput(raw,ItemStack.EMPTY)==raw,"Empty output buffer needs no metadata transformation");
    }
}
