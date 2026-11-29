package com.chi__you.cuisinejournal.compat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** The selected unofficial port mislabels ten item-output cooking-pot recipes as fluid kettles. */
public final class YoukaiTeaRecipePatch {
    private static final Set<String> TEAS=Set.of("black_tea","cornflower_tea","genmai_tea","green_tea","green_water",
            "oolong_tea","saidi_tea","sakura_honey_tea","tea_mocha","white_tea");
    private YoukaiTeaRecipePatch() {}

    public static int apply(Map<ResourceLocation,JsonElement> recipes,boolean installed){
        if(!installed)return 0;
        int changed=0;
        for(String tea:TEAS){
            var id=ResourceLocation.fromNamespaceAndPath("farmersdelight","cooking/"+tea);
            var raw=recipes.get(id);
            if(!(raw instanceof JsonObject recipe)||!text(recipe,"type","youkaishomecoming:kettle"))continue;
            if(!(recipe.get("result") instanceof JsonObject result)||result.has("amount")
                    ||!text(result,"id","youkaishomecoming:"+tea))continue;
            if(!(recipe.get("container") instanceof JsonObject container)||!text(container,"id","minecraft:glass_bottle")
                    ||!recipe.has("ingredients")||!recipe.get("ingredients").isJsonArray())continue;
            var fixed=recipe.deepCopy();fixed.addProperty("type","farmersdelight:cooking");
            recipes.put(id,fixed);changed++;
        }
        return changed;
    }

    private static boolean text(JsonObject json,String key,String expected){
        var value=json.get(key);
        return value!=null&&value.isJsonPrimitive()&&value.getAsJsonPrimitive().isString()&&expected.equals(value.getAsString());
    }
}
