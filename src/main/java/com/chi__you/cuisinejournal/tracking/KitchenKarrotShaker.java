package com.chi__you.cuisinejournal.tracking;

import com.chi__you.cuisinejournal.compat.HostReflection;

import com.chi__you.cuisinejournal.food.IngredientProvenance;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import java.util.*;

/** KitchenKarrot portable shaker ownership survives handoff and storage. */
public final class KitchenKarrotShaker {
    private static final String SHAKER="cuisinejournal:kitchen_karrot_shaker";
    private KitchenKarrotShaker() {}

    public static void shaken(ItemStack tool,LivingEntity user){
        if(!(user instanceof ServerPlayer player))return;
        var handler = tool.getCapability(Capabilities.ItemHandler.ITEM);
        if (handler != null) {
            var data=com.chi__you.cuisinejournal.data.StackData.read(tool);
            if(handler instanceof net.neoforged.neoforge.items.ItemStackHandler inventory&&data!=null&&data.contains("inv",10))
                inventory.deserializeNBT(player.registryAccess(),data.getCompound("inv"));
            var saved=new CompoundTag();saved.putUUID("owner",player.getUUID());var inputs=new ListTag();
            for(int slot=0;slot<5;slot++)inputs.add(handler.getStackInSlot(slot).copyWithCount(1).saveOptional(player.registryAccess()));
            saved.put("inputs",inputs);com.chi__you.cuisinejournal.data.StackData.put(tool,SHAKER,saved);
        }
    }

    public static ItemStack shakerResult(Object menu,net.minecraft.world.entity.player.Player user,IItemHandler handler,ItemStack raw){
        if(!(user instanceof ServerPlayer player)||raw.isEmpty())return raw;
        Object held=HostReflection.field(menu,"itemStack");
        if(!(held instanceof ItemStack tool))return raw;
        var saved=com.chi__you.cuisinejournal.data.StackData.has(tool)?com.chi__you.cuisinejournal.data.StackData.read(tool).getCompound(SHAKER):new CompoundTag();
        var inputs=new ArrayList<ItemStack>();boolean same=saved.getList("inputs",10).size()==5;
        for(int slot=0;slot<5;slot++){
            var input=handler.getStackInSlot(slot).copyWithCount(1);inputs.add(input);
            if(same&&!ItemStack.isSameItemSameComponents(input,ItemStack.parseOptional(player.registryAccess(),saved.getList("inputs",10).getCompound(slot))))same=false;
        }
        Set<UUID> owners=same&&saved.hasUUID("owner")?Set.of(saved.getUUID("owner")):Set.of();
        com.chi__you.cuisinejournal.data.StackData.remove(tool,SHAKER);
        ItemStack result=raw.copy();IngredientProvenance.sources(result,inputs);
        // The host now inserts or drops this result and unconditionally consumes the five inputs.
        DirectDropProgress.finish(player.level(),result,batch(result,owners,inputs,"kitchenkarrot:cocktail"));
        return result;
    }

    private static ProductionLedger.Batch batch(ItemStack result,Set<UUID> owners,List<ItemStack> inputs,String method){
        Set<String> ids=new HashSet<>();for(var input:inputs)if(!input.isEmpty())ids.add(BuiltInRegistries.ITEM.getKey(input.getItem()).toString());
        return new ProductionLedger.Batch(BuiltInRegistries.ITEM.getKey(result.getItem()).toString(),result.getCount(),owners,ids,method);
    }
}
