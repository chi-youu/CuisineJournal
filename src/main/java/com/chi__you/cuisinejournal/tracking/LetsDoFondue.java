package com.chi__you.cuisinejournal.tracking;

import com.chi__you.cuisinejournal.compat.HostReflection;
import com.chi__you.cuisinejournal.data.StackData;
import com.chi__you.cuisinejournal.food.IngredientProvenance;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Native melted portions retain independent source makers; dipping is the only cooking completion. */
public final class LetsDoFondue {
    private static final String MAKER="cuisinejournal:fondue_maker";
    private LetsDoFondue() {}
    private static boolean allows(BlockEntity owner,WorkstationDefinitions.Capability capability){
        if(owner==null)return false;
        var definition=WorkstationDefinitions.get(BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()));
        return definition==null||definition.enabled()&&definition.capabilities().contains(capability);
    }
    public static void inserted(BlockEntity owner){
        if(owner.getLevel()==null||owner.getLevel().isClientSide)return;
        Object raw=HostReflection.invoke(owner,"getMelting");
        if(!(raw instanceof ItemStack melting)||melting.isEmpty())return;
        var actor=ProductionTracker.actor();
        if(actor==null||!allows(owner,WorkstationDefinitions.Capability.ITEM_INPUT))StackData.remove(melting,MAKER);
        else StackData.putUUID(melting,MAKER,actor.getUUID());
        owner.setChanged();
    }
    public static ItemStack completed(BlockEntity owner,Player player,ItemStack bread,ItemStack portion,ItemStack result){
        if(!(player instanceof ServerPlayer server)||portion.isEmpty()||bread.isEmpty()||result.isEmpty())return result;
        if(!allows(owner,WorkstationDefinitions.Capability.ITEM_OUTPUT)
                ||!allows(owner,WorkstationDefinitions.Capability.DIRECT_INTERACTION))return result;
        Set<UUID> makers=new HashSet<>();var data=StackData.read(portion);
        if(data!=null&&data.hasUUID(MAKER))makers.add(data.getUUID(MAKER));
        makers.add(server.getUUID());
        IngredientProvenance.sources(result,List.of(portion,bread.copyWithCount(1)));
        Set<String> ingredients=Set.of(BuiltInRegistries.ITEM.getKey(portion.getItem()).toString(),
                BuiltInRegistries.ITEM.getKey(bread.getItem()).toString());
        var batch=new ProductionLedger.Batch(BuiltInRegistries.ITEM.getKey(result.getItem()).toString(),
                result.getCount(),makers,ingredients,"meadow:fondue");
        ProductionTracker.claimBatch(server,result,batch,CulinaryCredit.Source.INTERACTION);
        return result;
    }
}
