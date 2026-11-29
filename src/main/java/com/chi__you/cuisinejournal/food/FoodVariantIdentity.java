package com.chi__you.cuisinejournal.food;

import net.minecraft.world.item.ItemStack;

/** Shared identity for actual-stack queries; host adapters own how each variant behaves. */
public final class FoodVariantIdentity {
    public static final String PENDING_PRODUCTION = "cuisinejournal:pending_production";
    public static final String BATCH_COUNT = "cuisinejournal:production_batch_count";
    public static final String INPUT_OWNERS = "cuisinejournal:kaleidoscope_input_owners";
    /** Equality ignores only journal bookkeeping; native quality/serving values still distinguish products. */
    public static final java.util.Set<String> PRODUCTION_BOOKKEEPING = java.util.Set.of(
            com.chi__you.cuisinejournal.culinary.MealStamp.ROOT, PENDING_PRODUCTION,
            IngredientProvenance.KEY, BATCH_COUNT, INPUT_OWNERS);
    /** A newly claimed result: keep host grades and sources, but never copy pending credit. */
    public static final java.util.Set<String> CLAIMED_RESULT = java.util.Set.of(
            IngredientProvenance.KEY, KaleidoscopeFood.QUALITY, KaleidoscopeFood.INHERITED_STARS,
            LetsDoFood.BEER_QUALITY);
    /** Plate to serving: inherit quality and sources; do not clone drink grades or production credit. */
    public static final java.util.Set<String> PLATE_SERVING = java.util.Set.of(
            IngredientProvenance.KEY, KaleidoscopeFood.QUALITY,
            com.chi__you.cuisinejournal.culinary.MealStamp.ROOT);
    /** A still-pending container output must carry its claim and exact sources. */
    public static final java.util.Set<String> PENDING_OUTPUT = java.util.Set.of(
            PENDING_PRODUCTION, IngredientProvenance.KEY);

    private static final java.util.Set<String> QUALITY_KEYS = java.util.Set.of(
            com.chi__you.cuisinejournal.culinary.MealStamp.ROOT, KaleidoscopeFood.QUALITY,
            KaleidoscopeFood.INHERITED_STARS, LetsDoFood.BEER_QUALITY);

    public static void copyKeys(ItemStack source, ItemStack target, java.util.Set<String> keys) {
        boolean copyGrades = !java.util.Collections.disjoint(keys, QUALITY_KEYS)
                && CuisineFoodQuality.food(source) && CuisineFoodQuality.food(target);
        if (copyGrades && keys.contains(KaleidoscopeFood.QUALITY)) KaleidoscopeFood.inheritQuality(source, target);
        var data = com.chi__you.cuisinejournal.data.StackData.read(source);
        if (data == null) return;
        for (String key : keys) {
            if (!data.contains(key) || (QUALITY_KEYS.contains(key) && !copyGrades)) continue;
            if (key.equals(IngredientProvenance.KEY) && !keys.equals(PRODUCTION_BOOKKEEPING)
                    && !IngredientProvenance.acceptsProcessedOutput(target)) continue;
            if (key.equals(com.chi__you.cuisinejournal.culinary.MealStamp.ROOT)) {
                var stamp = com.chi__you.cuisinejournal.culinary.MealStamp.read(source);
                if (stamp != null) stamp.write(target);
            } else {
                com.chi__you.cuisinejournal.data.StackData.put(target, key, data.get(key).copy());
            }
        }
    }

    public static boolean sameProduct(ItemStack first, ItemStack second, java.util.Set<String> bookkeeping) {
        if (!ItemStack.isSameItem(first, second)) return false;
        var left = com.chi__you.cuisinejournal.data.StackData.has(first) ? com.chi__you.cuisinejournal.data.StackData.read(first).copy() : new net.minecraft.nbt.CompoundTag();
        var right = com.chi__you.cuisinejournal.data.StackData.has(second) ? com.chi__you.cuisinejournal.data.StackData.read(second).copy() : new net.minecraft.nbt.CompoundTag();
        for (String key : bookkeeping) { left.remove(key); right.remove(key); }
        var firstProduct = first.copy();
        var secondProduct = second.copy();
        com.chi__you.cuisinejournal.data.StackData.replace(firstProduct, left);
        com.chi__you.cuisinejournal.data.StackData.replace(secondProduct, right);
        return ItemStack.isSameItemSameComponents(firstProduct, secondProduct);
    }
    private FoodVariantIdentity() {}

    public static String variant(ItemStack stack) {
        if(stack.isEmpty()||stack.getComponentsPatch().isEmpty())return "";
        var registries=CuisineFoodRuntime.registries();
        var encoded=net.minecraft.core.component.DataComponentPatch.CODEC.encodeStart(
                registries.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),stack.getComponentsPatch()).getOrThrow();
        var state=new com.google.gson.JsonObject();state.add("components",encoded);
        if(LetsDoFood.wine(stack))state.addProperty("wineAgeYears",LetsDoFood.wineAgeYears(stack));
        var custom=com.chi__you.cuisinejournal.data.StackData.read(stack);
        if(custom!=null&&custom.contains("HotUntil"))state.addProperty("hot",GrillingFoodCompat.hot(stack));
        try {
            var digest=java.security.MessageDigest.getInstance("SHA-256");
            return java.util.HexFormat.of().formatHex(digest.digest(canonical(state).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        }catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    private static com.google.gson.JsonElement canonical(com.google.gson.JsonElement value){
        if(value.isJsonObject()){
            var result=new com.google.gson.JsonObject();
            value.getAsJsonObject().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
                    .forEach(entry->result.add(entry.getKey(),canonical(entry.getValue())));
            return result;
        }
        if(value.isJsonArray()){
            var result=new com.google.gson.JsonArray();for(var entry:value.getAsJsonArray())result.add(canonical(entry));return result;
        }
        return value;
    }

    public static boolean hasVariant(ItemStack stack) {
        return ModFoodCompat.host(stack)&&!stack.getComponentsPatch().isEmpty()
                ||com.chi__you.cuisinejournal.data.StackData.has(stack) && (com.chi__you.cuisinejournal.data.StackData.read(stack).contains(CakeFoodCompat.SERVING, 10)
                || ModFoodCompat.host(stack) || com.chi__you.cuisinejournal.data.StackData.read(stack).contains("HotUntil")
                ||com.chi__you.cuisinejournal.data.StackData.read(stack).contains(KaleidoscopeFood.SERVING, 10))
                || LetsDoFood.variant(stack) || KaleidoscopeFood.quality(stack) || KaleidoscopeFood.drink(stack)
                || IngredientProvenance.sources(stack) != null;
    }
}
