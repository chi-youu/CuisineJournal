package com.chi__you.cuisinejournal.food;

import com.chi__you.cuisinejournal.compat.HostReflection;

import com.chi__you.cuisinejournal.culinary.MealStamp;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.*;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import java.util.*;

/** Stack-aware contracts for the installed Let's Do generation, without a hard host dependency. */
public final class LetsDoFood {
    public static final String BEER_QUALITY="brewery.beer_quality";
    public static final String SERVING="cuisinejournal:lets_do_serving";
    private static final Set<String> MODS=Set.of("farm_and_charm","bakery","candlelight","brewery","vinery","meadow","herbalbrews","beachparty","camping","wildernature","bloomingnature");
    private LetsDoFood() {}
    public static boolean family(Object item,String name){return com.chi__you.cuisinejournal.compat.HostClasses.matches(item,name);}
    public static boolean wine(ItemStack stack){return family(stack.getItem(),"net.satisfy.vinery.core.item.DrinkBlockItem")
            ||family(stack.getItem(),"net.satisfy.nethervinery.core.block.NetherDrinkBlockItem");}
    public static boolean beer(ItemStack stack){return family(stack.getItem(),"net.satisfy.brewery.core.item.DrinkBlockItem");}
    public static boolean mapped(ItemStack stack){return wine(stack)||beer(stack);}
    public static boolean host(ItemStack stack){return !stack.isEmpty()&&(MODS.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())
            ||BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("nethervinery"));}
    public static boolean flask(ItemStack stack){return family(stack.getItem(),"net.satisfy.herbalbrews.core.items.FlaskItem");}
    private static boolean herbalDrink(ItemStack stack){return family(stack.getItem(),"net.satisfy.herbalbrews.core.items.DrinkBlockItem");}
    public static boolean marshmallow(ItemStack stack){return family(stack.getItem(),"net.satisfy.camping.core.world.item.MarshmallowOnAStickItem");}
    public static boolean roasting(ItemStack stack){return marshmallow(stack)&&com.chi__you.cuisinejournal.data.StackData.has(stack)&&com.chi__you.cuisinejournal.data.StackData.read(stack).getBoolean("marshmallowRoasting");}
    public static boolean capture(ItemStack stack){return (host(stack)||com.chi__you.cuisinejournal.data.StackData.has(stack)&&com.chi__you.cuisinejournal.data.StackData.read(stack).contains(SERVING))&&!flask(stack)&&!roasting(stack)&&!NetherVineryFoodCompat.delayed(stack);}
    public static boolean variant(ItemStack stack){return mapped(stack)||marshmallow(stack)||herbalDrink(stack)&&stack.has(net.minecraft.core.component.DataComponents.POTION_CONTENTS)||host(stack)&&com.chi__you.cuisinejournal.data.StackData.has(stack)
            &&(com.chi__you.cuisinejournal.data.StackData.read(stack).contains("StoredEffects")||com.chi__you.cuisinejournal.data.StackData.read(stack).contains("Effect")||com.chi__you.cuisinejournal.data.StackData.read(stack).contains(SERVING));}
    public static int beerStars(int quality){int grade=Math.max(0,Math.min(4,quality));return grade==4?5:grade;}
    public static int upgradedBeer(int quality,boolean today,boolean perfect){
        int grade=Math.max(0,Math.min(4,quality));return grade==0||grade==4?grade:Math.min(3,grade+(today?1:0)+(perfect?1:0));
    }
    private static int nativeBeerQuality(ItemStack stack){
        try{Object value=Class.forName("net.satisfy.brewery.core.item.DrinkBlockItem").getMethod("getQuality",ItemStack.class).invoke(null,stack);
            if(value instanceof Number number)return number.intValue();
        }catch(ReflectiveOperationException|LinkageError ignored){}
        return com.chi__you.cuisinejournal.data.StackData.has(stack)&&com.chi__you.cuisinejournal.data.StackData.read(stack).contains(BEER_QUALITY)
                ?com.chi__you.cuisinejournal.data.StackData.read(stack).getInt(BEER_QUALITY):3;
    }
    public static int beerQuality(ItemStack stack){return Math.max(0,Math.min(4,nativeBeerQuality(stack)));}
    public static int wineStars(int age,int yearsPerLevel){return Math.min(5,Math.max(0,age)/Math.max(1,yearsPerLevel));}
    public static boolean winePerfect(int age,int yearsPerLevel,int start,int perYear,int maximum){
        return wineStars(age,yearsPerLevel)==5&&(long)start+(long)Math.max(0,perYear)*Math.max(0,age)>=maximum;
    }
    private static Level level(){
        if(CuisineFoodRuntime.isClientThread())return com.chi__you.cuisinejournal.client.ClientWorldView.level();
        var server=com.chi__you.cuisinejournal.CuisineJournalServer.server();return server==null?null:server.overworld();
    }
    private static Object wineYear(ItemStack stack){
        var type=BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("vinery:wine_year"));
        return type==null?null:stack.get(type);
    }
    private static Object wineCall(String name,ItemStack stack){
        if(wineYear(stack)==null)return 0;
        try{return Class.forName("net.satisfy.vinery.core.wine.WineYears").getMethod(name,ItemStack.class,Level.class).invoke(null,stack,level());}
        catch(ReflectiveOperationException|LinkageError failure){return null;}
    }
    private static Object wineEffect(ItemStack stack){
        try{return Class.forName("net.satisfy.vinery.core.wine.WineEffects").getMethod("get",Item.class).invoke(null,stack.getItem());}
        catch(ReflectiveOperationException|LinkageError failure){return null;}
    }
    public static int wineAgeYears(ItemStack stack){
        if(!wine(stack))return 0;
        Object age=wineCall("getWineAgeYears",stack);return age instanceof Number number?number.intValue():0;
    }
    private static boolean ages(ItemStack stack){
        if(!Boolean.TRUE.equals(HostReflection.field(stack.getItem(),"scaleDurationWithAge")))return false;
        try{return Boolean.TRUE.equals(Class.forName("net.satisfy.vinery.core.wine.WineYears").getMethod("isAgingEnabled").invoke(null));}
        catch(ReflectiveOperationException|LinkageError failure){return false;}
    }
    private static int wineDuration(ItemStack stack,int base){
        if(!ages(stack)||wineYear(stack)==null)return base;
        try{Object value=Class.forName("net.satisfy.vinery.core.wine.WineYears")
                .getMethod("getEffectDuration",ItemStack.class,Level.class,int.class).invoke(null,stack,level(),base);
            return value instanceof Number number?number.intValue():base;
        }catch(ReflectiveOperationException|LinkageError failure){return base;}
    }
    public static int stars(ItemStack stack){
        if(beer(stack))return beerStars(beerQuality(stack));
        if(!wine(stack))return -1;
        Object amplifier=ages(stack)?wineCall("getEffectLevel",stack):0;
        return amplifier instanceof Number n?Math.min(5,Math.max(0,n.intValue())):0;
    }
    public static boolean winePerfect(ItemStack stack){
        if(!wine(stack))return false;
        Object definition=wineEffect(stack),maximum=HostReflection.invoke(wineYear(stack),"maxDuration");
        Object raw=HostReflection.invoke(definition,"duration");
        return stars(stack)==5&&raw instanceof Number base&&maximum instanceof Number cap
                &&wineDuration(stack,base.intValue())>=cap.intValue();
    }
    public static MealStamp display(ItemStack stack){
        var old=MealStamp.read(stack);int stars=stars(stack);
        return stars<0?old:new MealStamp(stars,wine(stack)?winePerfect(stack):old!=null&&old.perfect(),stars,
                old==null?null:old.cookId(),old==null?"":old.cookName());
    }
    public static void stamp(ItemStack stack,MealStamp stamp,boolean today){
        if (!CuisineFoodQuality.food(stack)) return;
        if(!mapped(stack))return;
        if(beer(stack)){
            int nativeQuality=nativeBeerQuality(stack);
            if(nativeQuality>=1&&nativeQuality<=3)
                com.chi__you.cuisinejournal.data.StackData.putInt(stack,BEER_QUALITY,upgradedBeer(nativeQuality,today,stamp.perfect()));
        }
        int stars=stars(stack);
        new MealStamp(stars,wine(stack)?winePerfect(stack):stamp.perfect(),stars,stamp.cookId(),stamp.cookName()).write(stack);
    }
    public static FoodProperties properties(ItemStack stack,FoodProperties original){
        if(flask(stack))return original;
        if(original==null&&stack.getItem() instanceof BlockItem block&&LetsDoPlacedFoods.known(block.getBlock())
                &&!DelightPlacedFoods.is(block.getBlock(),LetsDoPlacedFoods.TABLE)){
            var serving=LetsDoPlacedFoods.serving(block.getBlock(),block.getBlock().defaultBlockState());
            if(com.chi__you.cuisinejournal.data.StackData.has(serving)&&com.chi__you.cuisinejournal.data.StackData.read(serving).contains(SERVING)){var row=com.chi__you.cuisinejournal.data.StackData.read(serving).getCompound(SERVING);
                original=new FoodProperties.Builder().nutrition(row.getInt("nutrition")).saturationModifier(row.getFloat("saturation")).build();}
        }
        if(marshmallow(stack)){
            Object value=HostReflection.invokeDeclared(stack.getItem(),"resolveBaseFood",stack);
            if(value instanceof FoodProperties food)original=food;
        }
        if(com.chi__you.cuisinejournal.data.StackData.has(stack)&&com.chi__you.cuisinejournal.data.StackData.read(stack).contains(SERVING,10)){
            var serving=com.chi__you.cuisinejournal.data.StackData.read(stack).getCompound(SERVING);
            var b=new FoodProperties.Builder().nutrition(serving.getInt("nutrition")).saturationModifier(serving.getFloat("saturation"));
            if(original!=null)for(var effect:com.chi__you.cuisinejournal.food.FoodPropertiesAccess.effects(original))b.effect(()->new MobEffectInstance(effect.getFirst()),effect.getSecond());
            return b.build();
        }
        return original;
    }
    public static List<MobEffectInstance> effects(ItemStack stack,boolean guaranteed){
        List<MobEffectInstance> result=new ArrayList<>();
        if(wine(stack)){
            Object definition=wineEffect(stack),effect=HostReflection.invoke(definition,"effect");
            Object duration=HostReflection.invoke(definition,"duration"),amplifier=HostReflection.invoke(definition,"amplifier");
            Object ageLevel=ages(stack)?wineCall("getEffectLevel",stack):0;
            if(effect instanceof net.minecraft.core.Holder<?> holder&&holder.value() instanceof MobEffect mob&&duration instanceof Number base){
                int amp=(amplifier instanceof Number n?n.intValue():0)+(ageLevel instanceof Number n?n.intValue():0);
                result.add(new MobEffectInstance(EffectAccess.holder(mob),wineDuration(stack,base.intValue()),amp));
            }
        }else if(beer(stack)){
            Object nativeEffect=HostReflection.invokeDeclared(stack.getItem(),"calculateEffectForQuality",nativeBeerQuality(stack));
            if(nativeEffect instanceof MobEffectInstance effect)result.add(new MobEffectInstance(effect));
        }else if(herbalDrink(stack)){
            var contents=stack.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS,net.minecraft.world.item.alchemy.PotionContents.EMPTY);
            contents.forEachEffect(effect->result.add(new MobEffectInstance(effect)));
        }else if(host(stack)&&com.chi__you.cuisinejournal.data.StackData.has(stack)){
            var tag=com.chi__you.cuisinejournal.data.StackData.read(stack);
            if(tag.contains("Effect")){
                var id=ResourceLocation.tryParse(tag.getString("Effect"));
                if(id!=null)BuiltInRegistries.MOB_EFFECT.getOptional(id).ifPresent(effect->result.add(new MobEffectInstance(com.chi__you.cuisinejournal.food.EffectAccess.holder(effect),tag.getInt("EffectDuration"))));
            }
            for(var raw:tag.getList("StoredEffects",10)){var row=(net.minecraft.nbt.CompoundTag)raw;
                var effect=BuiltInRegistries.MOB_EFFECT.byId(row.getShort("id"));
                if(effect!=null&&row.getFloat("chance")>0&&(!guaranteed||row.getFloat("chance")>=1))
                    result.add(new MobEffectInstance(com.chi__you.cuisinejournal.food.EffectAccess.holder(effect),row.getInt("duration"),row.getInt("amplifier")));
            }
        }
        if(capture(stack)&&!mapped(stack)&&!(kitchenStage(stack)&&com.chi__you.cuisinejournal.data.StackData.has(stack)&&com.chi__you.cuisinejournal.data.StackData.read(stack).contains("StoredEffects",9))){var props=stack.getItem().getFoodProperties(stack,null);
            if(props!=null)for(var pair:com.chi__you.cuisinejournal.food.FoodPropertiesAccess.effects(props))if(pair.getSecond()>0&&(!guaranteed||pair.getSecond()>=1))
                result.add(new MobEffectInstance(pair.getFirst()));
        }
        return List.copyOf(result);
    }
    private static int number(Object value,String field,int fallback){var raw=HostReflection.field(value,field);return raw instanceof Number n?n.intValue():fallback;}
    public static boolean alcoholEffect(MobEffect effect){var id=com.chi__you.cuisinejournal.food.EffectAccess.id(effect);
        return id!=null&&id.getNamespace().equals("brewery")&&Set.of("drunk","blackout").contains(id.getPath());}
    public static boolean kitchenStage(ItemStack stack){return family(stack.getItem(),"net.satisfy.farm_and_charm.core.item.food.EffectFoodItem")
            ||family(stack.getItem(),"net.satisfy.farm_and_charm.core.item.food.EffectFoodBlockItem")
            ||family(stack.getItem(),"net.satisfy.foundation.food.IngredientEffectFoodItem")
            ||family(stack.getItem(),"net.satisfy.foundation.food.PlaceableIngredientEffectFoodItem");}
    public static int kitchenStageIndex(ItemStack stack){
        return stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                new net.minecraft.world.item.component.CustomModelData(0)).value();
    }
    public static ItemStack preserveStage(ItemStack before,ItemStack after){
        if(!kitchenStage(before)||after.isEmpty()||!ItemStack.isSameItem(before,after))return after;
        var result=after.copy();com.chi__you.cuisinejournal.data.StackData.inherit(before,result);return result;
    }
    public static boolean useAllowed(net.minecraft.world.entity.player.Player player,ItemStack stack){
        if(marshmallow(stack)){
            Object targeted=HostReflection.invokeDeclared(stack.getItem(),"isCampfireTargeted",player.level(),player);
            if(Boolean.TRUE.equals(targeted))return true;
        }
        return KaleidoscopeFood.useAllowed(player,stack);
    }
    public static void tick(net.minecraft.server.level.ServerPlayer player){
        if(CuisineGameplayRules.nativeEffectsEnabled()||player.tickCount%20!=0)return;
        if(!net.neoforged.fml.ModList.get().isLoaded("brewery"))return;
        Object state=HostReflection.invoke(player,"brewery$getAlcohol");
        Object amount=HostReflection.invoke(state,"getDrunkenness");
        if(amount instanceof Number n&&n.intValue()>0){
            HostReflection.invoke(state,"soberUp");
            try{var manager=Class.forName("net.satisfy.brewery.core.effect.alcohol.AlcoholManager");
                for(var method:manager.getMethods())if(method.getName().equals("syncAlcohol"))method.invoke(null,player,state);
            }catch(ReflectiveOperationException|LinkageError failure){com.chi__you.cuisinejournal.CuisineJournalLog.LOGGER.warn("Cannot synchronize Brewery sobriety",failure);}
        }
        for(String name:List.of("drunk","blackout"))BuiltInRegistries.MOB_EFFECT.getOptional(ResourceLocation.fromNamespaceAndPath("brewery",name)).ifPresent(effect -> com.chi__you.cuisinejournal.food.EffectAccess.remove(player, effect));
    }
}
