package com.chi__you.cuisinejournal.tracking;

import com.chi__you.cuisinejournal.compat.HostReflection;

import com.chi__you.cuisinejournal.food.IngredientProvenance;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.nbt.*;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.*;

/** Persistent manual-grill attribution; timer changes remain in each audited host's speed adapter. */
public final class ManualGrillProduction {
    private static final String KEY="cuisinejournal:manual_grill_owner";
    private ManualGrillProduction() {}
    public static void inserted(ItemStack stack,net.minecraft.world.entity.player.Player player){
        if(player==null||stack.isEmpty())return;
        com.chi__you.cuisinejournal.data.StackData.putUUID(stack,KEY,player.getUUID());
    }
    public static void output(BlockEntity be,ItemStack input,ItemStack result,String method){
        if(be.getLevel()==null||be.getLevel().isClientSide||result.isEmpty())return;
        IngredientProvenance.sources(result,List.of(input));
        Set<UUID> owners=com.chi__you.cuisinejournal.data.StackData.has(input)&&com.chi__you.cuisinejournal.data.StackData.read(input).hasUUID(KEY)?Set.of(com.chi__you.cuisinejournal.data.StackData.read(input).getUUID(KEY)):Set.of();
        com.chi__you.cuisinejournal.data.StackData.remove(result,KEY);
        com.chi__you.cuisinejournal.data.StackData.remove(result,com.chi__you.cuisinejournal.culinary.MealStamp.ROOT);
        var batch=new ProductionLedger.Batch(BuiltInRegistries.ITEM.getKey(result.getItem()).toString(),result.getCount(),owners,
                Set.of(BuiltInRegistries.ITEM.getKey(input.getItem()).toString()),method);
        ProductionTracker.pending(result,batch);
    }
    public static void bbqInserted(BlockEntity be,int slot){
        if(!bbqAllows(be,WorkstationDefinitions.Capability.ITEM_INPUT))return;
        Object raw=HostReflection.invoke(be,"getStack",slot);
        if(raw instanceof ItemStack stack)inserted(stack,ProductionTracker.actor());
    }
    private static boolean bbqAllows(BlockEntity be,WorkstationDefinitions.Capability capability){
        if(be==null||be.getLevel()==null||be.getLevel().isClientSide)return false;
        var rule=WorkstationDefinitions.get(BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()));
        return rule==null||rule.enabled()&&rule.adapter()==WorkstationDefinitions.Adapter.AUTO&&rule.capabilities().contains(capability)
                &&rule.acceptsRecipe(net.minecraft.resources.ResourceLocation.parse("barbequesdelight:grilling"));
    }
    public static void bbqOutput(BlockEntity be,ItemStack input,ItemStack result){
        if(bbqAllows(be,WorkstationDefinitions.Capability.ITEM_OUTPUT))output(be,input,result,"barbequesdelight:grilling");
        else clearInputOwner(result);
    }
    public static void bbqReturned(BlockEntity be,ItemStack result){
        clearInputOwner(result);
        if(!bbqAllows(be,WorkstationDefinitions.Capability.RIGHT_CLICK_TAKE))ProductionTracker.machinePickup(result);
    }
    private static boolean farmStoveAllows(BlockEntity be,WorkstationDefinitions.Capability capability){
        if(be.getLevel()==null||be.getLevel().isClientSide||ProductionTracker.station(be)==null)return false;
        var rule=WorkstationDefinitions.get(BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()));
        return rule==null||rule.enabled()&&rule.capabilities().contains(capability)
                &&rule.acceptsRecipe(com.chi__you.cuisinejournal.recipe.CookingMethod.CAMPFIRE.id());
    }
    public static void farmStoveInserted(BlockEntity be,int slot){
        if(!farmStoveAllows(be,WorkstationDefinitions.Capability.ITEM_INPUT))return;
        Object raw=HostReflection.invoke(be,"getGrillItem",slot);
        if(raw instanceof ItemStack stack)inserted(stack,ProductionTracker.actor());
    }
    public static void farmStoveOutput(BlockEntity be,ItemStack input,ItemStack result){
        if(farmStoveAllows(be,WorkstationDefinitions.Capability.ITEM_OUTPUT)&&!ItemStack.isSameItemSameComponents(input,result))
            output(be,input,result,com.chi__you.cuisinejournal.recipe.CookingMethod.CAMPFIRE.id().toString());
    }
    public static void clearInputOwner(ItemStack stack){com.chi__you.cuisinejournal.data.StackData.remove(stack,KEY);}
    public static void farmStoveReturned(BlockEntity be,ItemStack result,boolean directDrop){
        clearInputOwner(result);
        if(directDrop&&!farmStoveAllows(be,WorkstationDefinitions.Capability.DIRECT_DROP))ProductionTracker.machinePickup(result);
    }
    public static boolean farmStoveDelivered(BlockEntity be,net.minecraft.world.entity.player.Player player,ItemStack result){
        if(!farmStoveAllows(be,WorkstationDefinitions.Capability.RIGHT_CLICK_TAKE)){
            ProductionTracker.machinePickup(result);return player.getInventory().add(result);
        }
        return ProductionTracker.pickup(player.getInventory(),result);
    }
    public static void handOutput(net.minecraft.world.entity.player.Player player,ItemStack result){
        if(!(player instanceof net.minecraft.server.level.ServerPlayer server)||!com.chi__you.cuisinejournal.data.StackData.has(result)
                ||!com.chi__you.cuisinejournal.data.StackData.read(result).contains(ProductionTracker.PENDING,10))return;
        var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(result).getCompound(ProductionTracker.PENDING));
        if(!batch.method().equals("barbequesdelight:grilling"))return;
        com.chi__you.cuisinejournal.data.StackData.remove(result,ProductionTracker.PENDING);
        if(batch.belongsTo(server.getUUID()))
            com.chi__you.cuisinejournal.progression.CookingRewards.stampOutput(server,result,true,false,batch.count());
        ProductionTracker.claimBatch(server,result,batch,CulinaryCredit.Source.INTERACTION);
    }
}
