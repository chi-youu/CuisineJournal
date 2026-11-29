package com.chi__you.cuisinejournal.portsmoke;

import com.chi__you.cuisinejournal.culinary.MealStamp;
import com.chi__you.cuisinejournal.food.IngredientProvenance;
import com.chi__you.cuisinejournal.recipe.CulinaryRegistries;
import com.chi__you.cuisinejournal.tracking.ProductionLedger;
import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import com.google.gson.GsonBuilder;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Actual installed host completions in the isolated new world, not a full gameplay acceptance. */
@Mod(value="cuisinejournal_portsmoke",dist=Dist.DEDICATED_SERVER)
public final class ServerStationSmoke {
    private final List<String> checks=new ArrayList<>();
    private final List<String> knownHostDefects=new ArrayList<>();
    private int ticks;
    private final List<net.minecraft.world.entity.item.ItemEntity> ejected=new ArrayList<>();
    private boolean capturingEjection;
    private BlockEntity roofedTray;
    public ServerStationSmoke(){NeoForge.EVENT_BUS.addListener(this::tick);NeoForge.EVENT_BUS.addListener(this::joined);}
    private void joined(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(capturingEjection&&event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item)ejected.add(item);
    }
    private void tick(ServerTickEvent.Post event){
        ++ticks;
        if(ticks==10){
            var level=event.getServer().overworld();roofedTray=station(level,"kaleidoscope_cookery:bamboo_tray",101);
            level.setBlock(roofedTray.getBlockPos().above(2),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
            ((net.minecraft.world.Container)roofedTray).setItem(0,new ItemStack(net.minecraft.world.item.Items.KELP));
        }
        if(ticks!=40)return;
        Throwable failure=null;
        ServerPlayer testPlayer=null;
        try {
            var level=event.getServer().overworld();
            var player=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Port cook"));
            testPlayer=player;player.setPos(10,180,9);level.addNewPlayer(player);
            com.chi__you.cuisinejournal.progression.CookingSpeed.register("port-smoke",(actor,method)->1D);
            if(Boolean.getBoolean("cuisinejournal.hostRepairSmoke")){
                var tea=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("herbalbrews:green_tea")));
                herbalConsumption(level,player,tea);kitchenKarrot(level,player);farmCharmSilo(level,player);wineAndBeer(level,player);
            }else{
            cheese(level,player);jam(level,player);cauldron(level,player);
            candlelight(level,player,"candlelight:cooking_pot","farm_and_charm:pot_cooking",3);
            candlelight(level,player,"candlelight:cooking_pan","farm_and_charm:roaster",4);
            youkaiKettle(level,player);
            youkaiSteamer(level,player);
            youkaiFermentation(level,player);
            kitchenKarrot(level,player);
            wineAndBeer(level,player);
            stagedFoundationFood(level,player);
            manualLetsDo(level,player);
            fondue(level,player);
            vanillaProduction(level,player);
            ubeBaking(level,player);
            placedCakes(level,player);
            neapolitanCauldron(level,player);
            squidLoot(level);
            fruitComponents(level);
            karrotStations(level,player);
            vineryProduction(level,player);
            displayStorage(level,player);
            farmCharmStove(level,player,"farm_and_charm:stove");
            farmCharmStove(level,player,"candlelight:cobblestone_stove");
            farmCharmTopGrill(level,player,"farm_and_charm:stove");
            farmCharmTopGrill(level,player,"candlelight:cobblestone_stove");
            farmCharmSilo(level,player);
            herbalKettle(level,player,"herbalbrews:tea_kettle");
            herbalKettle(level,player,"herbalbrews:copper_tea_kettle");
            herbalLeaves(level,player);
            beachPalmBar(level,player);
            beachFridge(level,player);
            breweryProduction(level,player,"netherite_brewingstation");
            breweryProduction(level,player,"copper_brewingstation");
            breweryProduction(level,player,"wooden_brewingstation");
            campingGrill(level,player);
            blockheadsOven(level,player,"white_oven",67);
            blockheadsOven(level,player,"black_oven",68);
            blockheadsToaster(level,player);
            blockheadsCraft(level,player);
            blockheadsKitchenMenu(level,player,"cooking_table",71);
            blockheadsKitchenMenu(level,player,"white_cooking_table",72);
            blockheadsKitchenMenu(level,player,"black_cooking_table",73);
            bountifulGristmill(level,player);
            bountifulPlacedFoods(level,player);
            barbequesGrill(level,player);
            festiveChicken(level,player);
            blazier(level,player);
            copperPot(level,player);
            kaleidoscopeSingleStations(level,player);
            kaleidoscopeSteamer(level,player);
            kaleidoscopePortableSteamer(level,player);
            kaleidoscopeTray(level,player);
            kaleidoscopeTrayAutomation(level,player);
            kaleidoscopeNativeQuality(level,player);
            kaleidoscopePots(level,player);
            }
        } catch(Throwable error){failure=error;com.chi__you.cuisinejournal.CuisineJournalLog.LOGGER.error("Station smoke failed",error);}
        finally{if(testPlayer!=null)event.getServer().overworld().removePlayerImmediately(testPlayer,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}
        finish(event.getServer(),failure);
    }
    private void finish(net.minecraft.server.MinecraftServer server,Throwable failure){
        try {
            Path out=Path.of(System.getProperty("cuisinejournal.stationSmokeOutput"));Files.createDirectories(out.getParent());
            Files.writeString(out,new GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                    "scope","Native completion, extraction, authored inputs, components and fixed native timer boundaries; not full player interaction or long-run gameplay acceptance",
                    "success",failure==null,"checks",checks,"failure",failure==null?"":failure.toString(),"knownHostDefects",knownHostDefects)));
        } catch(Exception error){throw new IllegalStateException(error);}
        server.halt(false);
    }
    private void squidLoot(ServerLevel level){
        check(net.neoforged.fml.ModList.get().isLoaded("culturaldelights"),"squid loot: audited Cultural host is actually installed");
        for(String mob:List.of("squid","glow_squid")){
            var key=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,ResourceLocation.withDefaultNamespace("entities/"+mob));
            var table=level.getServer().reloadableRegistries().getLootTable(key);
            var json=net.minecraft.world.level.storage.loot.LootTable.DIRECT_CODEC.encodeStart(
                    level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),table).getOrThrow();
            var source=level.getServer().getResourceManager().getResource(ResourceLocation.withDefaultNamespace("loot_table/entities/"+mob+".json"));
            com.chi__you.cuisinejournal.CuisineJournalLog.LOGGER.info("Squid smoke resource {} selected from {}; parsed {}",mob,source.map(net.minecraft.server.packs.resources.Resource::sourcePackId).orElse("missing"),json);
            String ink=mob.equals("squid")?"minecraft:ink_sac":"minecraft:glow_ink_sac";
            check(namedItems(json,"culturaldelights:"+mob)==1,"squid loot: parsed native "+mob+" meat pool remains exactly once");
            check(namedItems(json,ink)==1,"squid loot: actual reloaded registry restores exactly one "+ink+" pool");
            check(namedItems(json,"dumplings_delight:calamari")==0,"squid loot: no output from an absent Dumplings host");
        }
    }
    private void kaleidoscopeNativeQuality(ServerLevel level,ServerPlayer player)throws Exception {
        var qualityClass=Class.forName("com.github.ysbbbbbb.kaleidoscopecookery.item.quality.Quality");var values=qualityClass.getEnumConstants();
        for(int grade=0;grade<4;grade++){
            var stack=new ItemStack(net.minecraft.world.item.Items.COOKED_BEEF);callStatic("com.github.ysbbbbbb.kaleidoscopecookery.item.quality.QualityUtils","setQuality",stack,values[grade]);
            check(com.chi__you.cuisinejournal.food.KaleidoscopeFood.quality(stack)&&com.chi__you.cuisinejournal.food.KaleidoscopeFood.qualityValue(stack)==grade&&com.chi__you.cuisinejournal.food.KaleidoscopeFood.stars(stack)==com.chi__you.cuisinejournal.food.KaleidoscopeFood.qualityStars(grade),"kaleidoscope native quality: actual host component grade"+grade+" maps to original journal star tier");
            var encoded=(net.minecraft.nbt.CompoundTag)stack.save(level.registryAccess());var restored=ItemStack.parseOptional(level.registryAccess(),encoded);check(ItemStack.isSameItemSameComponents(stack,restored),"kaleidoscope native quality: grade"+grade+" survives actual registry-aware stack codec");
            var serving=new ItemStack(net.minecraft.world.item.Items.COOKED_BEEF);com.chi__you.cuisinejournal.food.FoodVariantIdentity.copyKeys(stack,serving,com.chi__you.cuisinejournal.food.FoodVariantIdentity.PLATE_SERVING);
            check(com.chi__you.cuisinejournal.food.KaleidoscopeFood.qualityValue(serving)==grade&&com.chi__you.cuisinejournal.food.KaleidoscopeFood.quality(serving),"kaleidoscope native quality: serving component copy retains host grade"+grade+" even with no CUSTOM_DATA");
            com.chi__you.cuisinejournal.food.KaleidoscopeFood.stamp(stack,new MealStamp(3,true,5,player.getUUID(),"Port cook"),true);int upgraded=Math.max(0,grade-2);
            var nativeGrade=callStatic("com.github.ysbbbbbb.kaleidoscopecookery.item.quality.QualityUtils","getQuality",stack);
            check(((Number)call(nativeGrade,"getId")).intValue()==upgraded&&MealStamp.read(stack).stars()==com.chi__you.cuisinejournal.food.KaleidoscopeFood.qualityStars(upgraded)&&MealStamp.read(stack).perfect(),"kaleidoscope native quality: original today/perfect promotion writes actual native component for grade"+grade+" and matching journal stamp");
        }
    }
    private void kaleidoscopePots(ServerLevel level,ServerPlayer player)throws Exception {
        var pot=station(level,"kaleidoscope_cookery:pot",104);var pos=pot.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());player.getInventory().clearContent();player.setHealth(player.getMaxHealth());
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Pot supplier"));var supplierProfile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(supplier);
        try{
            level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(),3);player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("kaleidoscope_cookery:oil"))));kaleidoscopeUse(level,player,pot);
            var first=new ItemStack(net.minecraft.world.item.Items.BEEF);IngredientProvenance.sources(first,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));player.setItemInHand(InteractionHand.MAIN_HAND,first);kaleidoscopeUse(level,player,pot);supplier.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.BEEF));kaleidoscopeUse(level,supplier,pot);
            var before=profile.save();var otherBefore=supplierProfile.save();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("kaleidoscope_cookery:kitchen_shovel"))));kaleidoscopeUse(level,player,pot);
            int duration=((Number)field(pot,"currentTick")).intValue();var preview=(ItemStack)field(pot,"result");
            check(preview.is(net.minecraft.world.item.Items.COOKED_BEEF)&&preview.getCount()==2&&((Number)field(pot,"status")).intValue()==1&&((Number)field(pot,"stirFryCount")).intValue()==2,"kaleidoscope pot: real native shovel starts original two-beef recipe and consumes exactly one required stir, producing only a preview");
            check(!com.chi__you.cuisinejournal.data.StackData.has(preview)&&profile.save().equals(before)&&supplierProfile.save().equals(otherBefore),"kaleidoscope pot: original recipe preview cannot receive pending credit or cooking rewards");
            kaleidoscopeTick(level,pot);check(((Number)field(pot,"currentTick")).intValue()==duration-1&&((Number)field(pot,"stirFryCount")).intValue()==2,"kaleidoscope pot: required manual stir window remains native -1 and speed cannot perform player stirring");
            kaleidoscopeUse(level,player,pot);kaleidoscopeUse(level,player,pot);check(((Number)field(pot,"stirFryCount")).intValue()==0,"kaleidoscope pot: actual native shovel interactions complete the remaining two stirs");
            int waiting=((Number)field(pot,"currentTick")).intValue();kaleidoscopeTick(level,pot);check(((Number)field(pot,"currentTick")).intValue()==waiting-2,"kaleidoscope pot: only separated passive cooking wait accelerates after actual manual stirring is complete");
            kaleidoscopeTimerPolicies(level,player,pot,"currentTick");level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);int cold=((Number)field(pot,"currentTick")).intValue();kaleidoscopeTick(level,pot);check(((Number)field(pot,"currentTick")).intValue()==cold,"kaleidoscope pot: real native heat removal pauses cooking and bonus");level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(),3);
            var saved=pot.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,pot.getBlockState(),saved,level.registryAccess());check(restored!=null&&restored.getPersistentData().equals(pot.getPersistentData()),"kaleidoscope pot: actual native in-progress codec retains contributors and preview without premature credit");level.setBlockEntity(restored);pot=restored;set(pot,"currentTick",1);kaleidoscopeTick(level,pot);
            var output=(ItemStack)field(pot,"result");var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(output).getCompound(ProductionTracker.PENDING));
            check(((Number)field(pot,"status")).intValue()==2&&((Number)field(pot,"currentTick")).intValue()==800&&batch.count()==2&&batch.contributors().equals(java.util.Set.of(player.getUUID(),supplier.getUUID()))&&IngredientProvenance.sources(output).contains("minecraft:apple")&&profile.save().equals(before)&&supplierProfile.save().equals(otherBefore),"kaleidoscope pot: true native ready transition creates one exact two-supplier batch and preserves full original burn window without premature rewards");
            kaleidoscopeTick(level,pot);check(((Number)field(pot,"currentTick")).intValue()==799,"kaleidoscope pot: finished burn deadline remains native -1 rather than accelerated waiting");
            player.setShiftKeyDown(true);kaleidoscopeUse(level,player,pot);player.setShiftKeyDown(false);var delivered=player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.COOKED_BEEF)).findFirst().orElseThrow();quality(player,delivered,"kaleidoscope pot actual shovel delivery");
            check(delivered.getCount()==2&&((Number)field(pot,"status")).intValue()==0&&!profile.save().equals(before)&&supplierProfile.save().equals(otherBefore),"kaleidoscope pot: actual native shovel extraction hands over both physical outputs and claims only receiving contributor");
            var claimed=profile.save();check(!Boolean.TRUE.equals(call(pot,"takeOutProduct",level,player,player.getMainHandItem()))&&profile.save().equals(claimed),"kaleidoscope pot: native empty reset cannot replay produced batch");
            kaleidoscopeStockpot(level,player,supplier,false);
            kaleidoscopeStockpot(level,player,supplier,true);
        }finally{player.setShiftKeyDown(false);player.getInventory().clearContent();supplier.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos,false);level.removeBlock(pos.below(),false);}
    }
    private void kaleidoscopeStockpot(ServerLevel level,ServerPlayer player,ServerPlayer supplier,boolean milkTea)throws Exception {
        var be=station(level,"kaleidoscope_cookery:stockpot",105);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());player.getInventory().clearContent();supplier.getInventory().clearContent();
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var other=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(supplier);
        try{
            level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(),3);supplier.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(milkTea?net.minecraft.world.item.Items.MILK_BUCKET:net.minecraft.world.item.Items.WATER_BUCKET));kaleidoscopeUse(level,supplier,be);
            check(((Number)field(be,"status")).intValue()==1&&supplier.getMainHandItem().is(net.minecraft.world.item.Items.BUCKET),"kaleidoscope stockpot: actual native soup-base insertion consumes "+(milkTea?"milk":"water")+" and returns its original bucket");
            var recipe=recipe(level,"kaleidoscope_cookery:stockpot/"+(milkTea?"clay_pot_milk_tea_count_3":"dumpling_count_3"));int index=0;for(var ingredient:recipe.getIngredients())if(!ingredient.isEmpty()){
                var actor=index++%2==0?player:supplier;var input=ingredient.getItems()[0].copyWithCount(1);if(actor==player)IngredientProvenance.sources(input,List.of(new ItemStack(net.minecraft.world.item.Items.CARROT)));actor.setItemInHand(InteractionHand.MAIN_HAND,input);kaleidoscopeUse(level,actor,be);
            }
            var before=profile.save();var otherBefore=other.save();kaleidoscopeTick(level,be);check(((Number)field(be,"status")).intValue()==1,"kaleidoscope stockpot: original open-lid native tick cannot select or start cooking recipe");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("kaleidoscope_cookery:stockpot_lid"))));kaleidoscopeUse(level,player,be);
            var clock=(net.minecraft.world.level.storage.ServerLevelData)level.getLevelData();long time=level.getGameTime();try{clock.setGameTime(time+Math.floorMod(-time,5));kaleidoscopeTick(level,be);}finally{clock.setGameTime(time);}
            var preview=(ItemStack)field(be,"result");check(((Number)field(be,"status")).intValue()==2&&preview.is(recipe.getResultItem(level.registryAccess()).getItem())&&preview.getCount()==3&&(!com.chi__you.cuisinejournal.data.StackData.has(preview)||!com.chi__you.cuisinejournal.data.StackData.read(preview).contains(ProductionTracker.PENDING))&&profile.save().equals(before)&&other.save().equals(otherBefore),"kaleidoscope stockpot: native sealed recipe selection creates its original three-serving preview without a completed batch");
            int remaining=((Number)field(be,"currentTick")).intValue();kaleidoscopeTick(level,be);check(((Number)field(be,"currentTick")).intValue()==remaining-2,"kaleidoscope stockpot: native sealed passive wait accelerates after original recipe setup");kaleidoscopeTimerPolicies(level,player,be,"currentTick");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);kaleidoscopeUse(level,player,be);int paused=((Number)field(be,"currentTick")).intValue();kaleidoscopeTick(level,be);check(((Number)field(be,"currentTick")).intValue()==paused&&player.getMainHandItem().is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("kaleidoscope_cookery:stockpot_lid"))),"kaleidoscope stockpot: actual native opening returns lid and pauses waiting including passive bonus");kaleidoscopeUse(level,player,be);
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());check(restored!=null&&restored.getPersistentData().equals(be.getPersistentData()),"kaleidoscope stockpot: real BE codec retains soup-base source and ingredient contributors mid-wait");level.setBlockEntity(restored);be=restored;set(be,"currentTick",0);kaleidoscopeTick(level,be);
            var output=(ItemStack)field(be,"result");var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(output).getCompound(ProductionTracker.PENDING));
            check(((Number)field(be,"status")).intValue()==3&&((Number)field(be,"takeoutCount")).intValue()==3&&batch.count()==3&&batch.contributors().equals(java.util.Set.of(player.getUUID(),supplier.getUUID()))&&IngredientProvenance.sources(output).contains(milkTea?"minecraft:milk_bucket":"minecraft:water_bucket")&&IngredientProvenance.sources(output).contains("minecraft:carrot")&&profile.save().equals(before)&&other.save().equals(otherBefore),"kaleidoscope stockpot: actual native ready transition clears real ingredients and captures exact supplier union, soup-base source and three servings without early rewards");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);kaleidoscopeUse(level,player,be);player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.FLOWER_POT,2));kaleidoscopeUse(level,player,be);
            var first=milkTea?player.getInventory().items.stream().filter(item->item.is(output.getItem())).findFirst().orElseThrow():player.getInventory().items.stream().filter(item->item.is(output.getItem())).findFirst().orElseThrow();
            if(!milkTea)quality(player,first,"kaleidoscope stockpot first native serving");
            check(first.getCount()==1&&player.getMainHandItem().getCount()==(milkTea?1:2)&&((Number)field(be,"takeoutCount")).intValue()==2&&(milkTea?MealStamp.read(first)==null&&profile.save().equals(before):!profile.save().equals(before)),"kaleidoscope stockpot: native first serving preserves exact carrier rule and "+(milkTea?"milk tea remains outside cooking growth":"claims only the accepted dumpling"));
            supplier.getInventory().clearContent();supplier.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.FLOWER_POT,2));kaleidoscopeUse(level,supplier,be);kaleidoscopeUse(level,supplier,be);
            check(((Number)field(be,"status")).intValue()==0&&((ItemStack)field(be,"result")).isEmpty()&&(milkTea?other.save().equals(otherBefore):!other.save().equals(otherBefore)),"kaleidoscope stockpot: actual last two servings exhaust original count and "+(milkTea?"native milk tea never earns cuisine growth":"reward their receiving contributor"));
            if(milkTea){
                check(!CulinaryRegistries.current().isTracked(ResourceLocation.parse("kaleidoscope_cookery:clay_pot_milk_tea")),"kaleidoscope stockpot: native-only milk tea is not silently promoted into tracked zero-nutrition food");
                var drink=first.copyWithCount(1);player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON,200));
                var returned=drink.finishUsingItem(level,player);check(!player.hasEffect(net.minecraft.world.effect.MobEffects.POISON)&&returned.is(net.minecraft.world.item.Items.FLOWER_POT)&&profile.save().equals(before),"kaleidoscope stockpot: original milk-tea finishUsingItem still cures harmful effect and returns flower pot without journal growth");
            }
        }finally{level.removeBlock(pos,false);level.removeBlock(pos.below(),false);player.setPos(previous);player.getInventory().clearContent();supplier.getInventory().clearContent();}
    }
    private void copperTick(ServerLevel level,BlockEntity be)throws Exception {call(be,"cookingTick",level,be.getBlockPos(),be.getBlockState(),be);}
    @SuppressWarnings({"rawtypes","unchecked"})
    private void kaleidoscopeFlag(ServerLevel level,BlockEntity be,String name,boolean value){
        var property=(net.minecraft.world.level.block.state.properties.Property)be.getBlockState().getBlock().getStateDefinition().getProperty(name);
        level.setBlock(be.getBlockPos(),be.getBlockState().setValue(property,value),2);
    }
    private void kaleidoscopeSteamer(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"kaleidoscope_cookery:steamer",98);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());player.getInventory().clearContent();
        var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Steam supplier"));
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var other=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(supplier);
        try{
            level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(),3);kaleidoscopeFlag(level,be,"half",false);
            var dough=BuiltInRegistries.ITEM.get(ResourceLocation.parse("kaleidoscope_cookery:stuffed_dough_food"));var baozi=BuiltInRegistries.ITEM.get(ResourceLocation.parse("kaleidoscope_cookery:baozi"));
            var input=new ItemStack(dough,2);IngredientProvenance.sources(input,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));player.setItemInHand(InteractionHand.MAIN_HAND,input);kaleidoscopeUse(level,player,be);
            supplier.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(dough,2));kaleidoscopeUse(level,supplier,be);
            var items=(List<ItemStack>)call(be,"getItems");var progress=(int[])call(be,"getCookingProgress");var times=(int[])call(be,"getCookingTime");
            check(items.stream().filter(item->!item.isEmpty()).count()==4&&player.getMainHandItem().isEmpty()&&supplier.getMainHandItem().isEmpty(),"kaleidoscope steamer: actual native two-player item-phase insertion consumes four physical inputs");
            var before=profile.save();var otherBefore=other.save();call(be,"updateLitLevel",level);kaleidoscopeFlag(level,be,"has_lid",false);kaleidoscopeTick(level,be);
            check(progress[0]==0&&progress[2]==0&&profile.save().equals(before),"kaleidoscope steamer: open native lid with no upper basket does not progress or receive speed bonus");
            kaleidoscopeFlag(level,be,"has_lid",true);kaleidoscopeTick(level,be);
            check(progress[0]==2&&progress[2]==2,"kaleidoscope steamer: heated closed-lid native wait adds two per live physical slot");
            level.setBlock(pos.above(),be.getBlockState().setValue((net.minecraft.world.level.block.state.properties.BooleanProperty)be.getBlockState().getBlock().getStateDefinition().getProperty("has_lid"),true),2);kaleidoscopeFlag(level,be,"has_lid",false);kaleidoscopeTick(level,be);
            check(progress[0]==4&&progress[2]==4,"kaleidoscope steamer: native upper basket seals the lower open lid and allows only its real cooking step");level.removeBlock(pos.above(),false);kaleidoscopeFlag(level,be,"has_lid",true);
            var activeSteamer=be;kaleidoscopeArrayPolicies(be,"cookingProgress",1,()->kaleidoscopeTick(level,activeSteamer));int warmProgress=progress[0];
            var state=be.getBlockState();level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);set(be,"litLevel",0);kaleidoscopeTick(level,be);
            check(progress[0]==warmProgress-2&&progress[2]==warmProgress-2,"kaleidoscope steamer: actual cold native cooldown removes two and is never accelerated");level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(),3);call(be,"updateLitLevel",level);
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,state,saved,level.registryAccess());check(restored!=null,"kaleidoscope steamer: actual registry-aware BE codec restores active inventory");level.setBlockEntity(restored);be=restored;call(be,"updateLitLevel",level);
            items=(List<ItemStack>)call(be,"getItems");progress=(int[])call(be,"getCookingProgress");times=(int[])call(be,"getCookingTime");
            for(int slot=0;slot<4;slot++)progress[slot]=times[slot];kaleidoscopeTick(level,be);
            for(int slot=0;slot<4;slot++){
                var output=items.get(slot);var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(output).getCompound(ProductionTracker.PENDING));
                check(output.is(baozi)&&times[slot]==-1&&batch.count()==1&&batch.contributors().equals(java.util.Set.of(slot<2?player.getUUID():supplier.getUUID())),"kaleidoscope steamer: native completed slot"+slot+" retains only its exact original supplier");
                if(slot<2)check(IngredientProvenance.sources(output).contains("minecraft:apple"),"kaleidoscope steamer: native transformed slot"+slot+" retains upstream apple source");
            }
            check(profile.save().equals(before)&&other.save().equals(otherBefore),"kaleidoscope steamer: native completed food waits for accepted delivery before cooking rewards");
            var completed=items.stream().map(ItemStack::copy).toList();kaleidoscopeTick(level,be);
            for(int slot=0;slot<4;slot++)check(ItemStack.isSameItemSameComponents(completed.get(slot),items.get(slot)),"kaleidoscope steamer: native ready-slot revisit does not replace pending components or regenerate production in slot"+slot);
            var drops=(List<ItemStack>)call(be,"dropAsItem",level);check(drops.size()==2,"kaleidoscope steamer: full-height basket splits into two actual native portable items");
            var firstData=drops.getFirst().get(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA).copyTag();var portable=net.minecraft.core.NonNullList.withSize(4,ItemStack.EMPTY);net.minecraft.world.ContainerHelper.loadAllItems(firstData,portable,level.registryAccess());
            for(int slot=0;slot<4;slot++)check(ItemStack.isSameItemSameComponents(portable.get(slot),items.get(slot)),"kaleidoscope steamer: native portable split preserves exact ready food components in slot"+slot);
            var carried=station(level,"kaleidoscope_cookery:steamer",99);carried.loadWithComponents(firstData,level.registryAccess());var carriedItems=(List<ItemStack>)call(carried,"getItems");
            for(int slot=0;slot<4;slot++)check(ItemStack.isSameItemSameComponents(carriedItems.get(slot),items.get(slot)),"kaleidoscope steamer: native portable reload retains pending exact supplier in slot"+slot);
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);kaleidoscopeUse(level,player,carried);quality(player,player.getMainHandItem(),"kaleidoscope steamer actual hand");
            check(!profile.save().equals(before)&&other.save().equals(otherBefore)&&carriedItems.stream().allMatch(ItemStack::isEmpty),"kaleidoscope steamer: native take-all accepts actual food and rewards only the receiving original contributor");
            var claimed=profile.save();check(Boolean.TRUE.equals(call(carried,"takeFood",level,player))&&profile.save().equals(claimed)&&level.getBlockState(carried.getBlockPos()).isAir(),"kaleidoscope steamer: native empty-basket retrieval preserves its own removal behavior without replaying food rewards");level.removeBlock(carried.getBlockPos(),false);
        }finally{level.removeBlock(pos.above(),false);level.removeBlock(pos,false);level.removeBlock(pos.below(),false);player.setPos(previous);player.getInventory().clearContent();supplier.getInventory().clearContent();}
    }
    @SuppressWarnings("unchecked")
    private void kaleidoscopePortableSteamer(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"kaleidoscope_cookery:steamer",102);var pos=be.getBlockPos();var target=pos.offset(0,0,4);var previous=player.position();var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        try{
            player.getInventory().clearContent();player.setPos(pos.getCenter());var input=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("kaleidoscope_cookery:stuffed_dough_food")));
            IngredientProvenance.sources(input,List.of(new ItemStack(net.minecraft.world.item.Items.CARROT)));input.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Portable ingredient"));player.setItemInHand(InteractionHand.MAIN_HAND,input);kaleidoscopeUse(level,player,be);
            var raw=((List<ItemStack>)call(be,"getItems")).getFirst().copy();((int[])call(be,"getCookingProgress"))[0]=10;
            var portable=((List<ItemStack>)call(be,"dropAsItem",level)).getFirst();var before=profile.save();level.removeBlock(pos,false);level.setBlock(target.below(),net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(),3);player.setPos(target.getCenter().add(2,0,0));player.setItemInHand(InteractionHand.MAIN_HAND,portable);
            var hit=new net.minecraft.world.phys.BlockHitResult(target.below().getCenter().add(0,.5,0),net.minecraft.core.Direction.UP,target.below(),false);
            var context=new net.minecraft.world.item.context.BlockPlaceContext(player,InteractionHand.MAIN_HAND,portable,hit);
            check(((net.minecraft.world.item.BlockItem)portable.getItem()).place(context).consumesAction(),"kaleidoscope steamer portable: actual native BlockItem.place consumes the original filled basket");
            be=java.util.Objects.requireNonNull(level.getBlockEntity(target));var stored=(List<ItemStack>)call(be,"getItems");var progress=(int[])call(be,"getCookingProgress");var times=(int[])call(be,"getCookingTime");
            check(player.getMainHandItem().isEmpty()&&progress[0]==10&&ItemStack.isSameItemSameComponents(raw,stored.getFirst())&&profile.save().equals(before),"kaleidoscope steamer portable: real native placement restores raw custom name/source/portable supplier and original cooking progress without production credit");
            kaleidoscopeFlag(level,be,"has_lid",true);call(be,"updateLitLevel",level);progress[0]=times[0];kaleidoscopeTick(level,be);
            var output=stored.getFirst();var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(output).getCompound(ProductionTracker.PENDING));
            check(batch.contributors().equals(java.util.Set.of(player.getUUID()))&&IngredientProvenance.sources(output).contains("minecraft:carrot")&&profile.save().equals(before),"kaleidoscope steamer portable: real post-placement native cooking recovers original supplier from physical ingredient instead of attributing a nearby player");
            kaleidoscopeUse(level,player,be);quality(player,player.getMainHandItem(),"kaleidoscope steamer portable native take");check(!profile.save().equals(before),"kaleidoscope steamer portable: accepted original supplier claims the actually cooked relocated meal once");
        }finally{level.removeBlock(pos,false);level.removeBlock(target,false);level.removeBlock(target.below(),false);player.setPos(previous);player.getInventory().clearContent();}
    }
    private void kaleidoscopeArrayPolicies(BlockEntity be,String timer,int nativeStep,Action tick)throws Exception {
        var rollback=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();var current=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");current.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);
        try{
            for(String disabled:List.of("timed_processing","station","adapter","recipe_type")){
                rollback.run();var caps=new java.util.HashSet<>(original.capabilities());if(disabled.equals("timed_processing"))caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING);
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,!disabled.equals("station"),disabled.equals("adapter")?com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Adapter.FURNACE:original.adapter(),original.method(),caps,disabled.equals("recipe_type")?java.util.Set.of(ResourceLocation.withDefaultNamespace("smelting")):original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                int before=((int[])field(be,timer))[0];tick.run();check(((int[])field(be,timer))[0]==before+nativeStep,"kaleidoscope arrays: live "+id+" "+disabled+" disable preserves native step before cached speed is read");
            }
            rollback.run();int before=((int[])field(be,timer))[0];tick.run();check(((int[])field(be,timer))[0]==before+2*nativeStep,"kaleidoscope arrays: restoring "+id+" resumes native matched passive speed");
        }finally{rollback.run();}
    }
    private void kaleidoscopeTrayStep(ServerLevel level,BlockEntity be){
        long old=level.getGameTime(),offset=be.getBlockPos().getX()+be.getBlockPos().getY()+be.getBlockPos().getZ();
        var clock=(net.minecraft.world.level.storage.ServerLevelData)level.getLevelData();
        try{clock.setGameTime(old+Math.floorMod(-old-offset,19));kaleidoscopeTick(level,be);}finally{clock.setGameTime(old);}
    }
    private void kaleidoscopeTray(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"kaleidoscope_cookery:bamboo_tray",100);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());player.getInventory().clearContent();
        boolean rain=level.isRaining(),thunder=level.isThundering();float rainLevel=level.getRainLevel(1),thunderLevel=level.getThunderLevel(1);var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        try{
            level.setWeatherParameters(6000,0,false,false);level.setRainLevel(0);level.setThunderLevel(0);var input=new ItemStack(net.minecraft.world.item.Items.KELP,3);IngredientProvenance.sources(input,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));var inserted=be;
            operation(player,be,()->check(Boolean.TRUE.equals(call(inserted,"onPutItem",level,player,input,0)),"kaleidoscope tray: native targeted insertion accepts three physical kelp"));
            check(input.isEmpty(),"kaleidoscope tray: native survival insertion consumes the actual held stack");var before=profile.save();
            check(roofedTray!=null&&!level.canSeeSky(roofedTray.getBlockPos().above()),"kaleidoscope tray: roof fixture has actually settled native sky lighting across prior server ticks");
            ((int[])field(roofedTray,"processingProgress"))[0]=0;kaleidoscopeTrayStep(level,roofedTray);
            check(((int[])field(roofedTray,"processingProgress"))[0]==0,"kaleidoscope tray: opaque roof prevents native drying and all passive speed progress");
            kaleidoscopeTrayStep(level,be);var progress=(int[])field(be,"processingProgress");
            check(progress[0]==38,"kaleidoscope tray: real exposed native nineteen-tick drying step receives exactly nineteen bonus ticks");
            var activeTray=be;kaleidoscopeArrayPolicies(be,"processingProgress",19,()->kaleidoscopeTrayStep(level,activeTray));
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());check(restored!=null&&restored.getPersistentData().equals(be.getPersistentData()),"kaleidoscope tray: actual BE codec restores active input ledger and native environmental progress");level.setBlockEntity(restored);be=restored;progress=(int[])field(be,"processingProgress");progress[0]=1800-19;kaleidoscopeTrayStep(level,be);
            var container=(net.minecraft.world.Container)be;var output=container.getItem(0);var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(output).getCompound(ProductionTracker.PENDING));
            check(output.is(net.minecraft.world.item.Items.DRIED_KELP)&&output.getCount()==3&&progress[0]==1800&&batch.count()==3&&batch.belongsTo(player.getUUID())&&IngredientProvenance.sources(output).contains("minecraft:apple"),"kaleidoscope tray: original drying recipe completes exact physical count and supplier/source batch without overshooting native duration");
            var completed=output.copy();kaleidoscopeTrayStep(level,be);check(ItemStack.isSameItemSameComponents(completed,container.getItem(0))&&profile.save().equals(before),"kaleidoscope tray: repeated same-weather native tick preserves completed food and gives no early rewards");
            check(!((net.minecraft.world.WorldlyContainer)be).canTakeItemThroughFace(0,output,net.minecraft.core.Direction.UP)&&((net.minecraft.world.WorldlyContainer)be).canTakeItemThroughFace(0,output,net.minecraft.core.Direction.DOWN),"kaleidoscope tray: native automation still only extracts completed slots downward");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);var taken=be;operation(player,be,()->check(Boolean.TRUE.equals(call(taken,"onTakeOut",level,player,0,false)),"kaleidoscope tray: actual native one-item extraction succeeds"));quality(player,player.getMainHandItem(),"kaleidoscope tray first physical serving");
            check(player.getMainHandItem().getCount()==1&&container.getItem(0).getCount()==2&&!profile.save().equals(before),"kaleidoscope tray: one native serving leaves two original pending servings and claims only the delivered count");
            var claimed=profile.save();player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);operation(player,be,()->check(Boolean.TRUE.equals(call(taken,"onTakeOut",level,player,0,true)),"kaleidoscope tray: actual native take-all extracts the remaining physical count"));
            check(player.getMainHandItem().getCount()==2&&container.getItem(0).isEmpty()&&!profile.save().equals(claimed),"kaleidoscope tray: remaining two servings are delivered exactly once");
            var wetInput=new ItemStack(net.minecraft.world.item.Items.DRIED_KELP,2);operation(player,be,()->check(Boolean.TRUE.equals(call(taken,"onPutItem",level,player,wetInput,1)),"kaleidoscope tray: native wetting input inserts into an independent physical slot"));
            level.setWeatherParameters(0,6000,true,false);level.setRainLevel(1);level.setThunderLevel(0);check(level.isRainingAt(pos.above()),"kaleidoscope tray: actual overworld rainfall reaches the tray's native wetting sample");
            kaleidoscopeTrayStep(level,be);check(progress[1]==38,"kaleidoscope tray: native rainfall selects wetting, not drying, and receives only its matched passive step");
            progress[1]=900-19;kaleidoscopeTrayStep(level,be);check(container.getItem(1).is(net.minecraft.world.item.Items.KELP)&&container.getItem(1).getCount()==2&&progress[1]==900,"kaleidoscope tray: native wetting recipe returns exactly two kelp at its original duration");
            var wetDone=container.getItem(1).copy();kaleidoscopeTrayStep(level,be);check(ItemStack.isSameItemSameComponents(wetDone,container.getItem(1)),"kaleidoscope tray: repeated wet weather does not reprocess completed slots");
        }finally{level.setWeatherParameters(0,6000,rain,thunder);level.setRainLevel(rainLevel);level.setThunderLevel(thunderLevel);level.removeBlock(pos,false);if(roofedTray!=null){level.removeBlock(roofedTray.getBlockPos().above(2),false);level.removeBlock(roofedTray.getBlockPos(),false);}player.setPos(previous);player.getInventory().clearContent();}
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private void kaleidoscopeTick(ServerLevel level,BlockEntity be){
        net.minecraft.world.level.block.entity.BlockEntityTicker ticker=((net.minecraft.world.level.block.EntityBlock)be.getBlockState().getBlock()).getTicker(level,be.getBlockState(),be.getType());
        check(ticker!=null,"kaleidoscope: native block selects its actual ticker");ticker.tick(level,be.getBlockPos(),be.getBlockState(),be);
    }
    private void kaleidoscopeTrayAutomation(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"kaleidoscope_cookery:bamboo_tray",103);var pos=be.getBlockPos();boolean rain=level.isRaining(),thunder=level.isThundering();float rainLevel=level.getRainLevel(1),thunderLevel=level.getThunderLevel(1);
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var before=profile.save();
        try{
            level.setWeatherParameters(6000,0,false,false);level.setRainLevel(0);level.setThunderLevel(0);
            var top=(net.neoforged.neoforge.items.IItemHandler)call(be,"getItemHandler",net.minecraft.core.Direction.UP);var down=(net.neoforged.neoforge.items.IItemHandler)call(be,"getItemHandler",net.minecraft.core.Direction.DOWN);
            var raw=new ItemStack(net.minecraft.world.item.Items.KELP,2);IngredientProvenance.sources(raw,List.of(new ItemStack(net.minecraft.world.item.Items.CARROT)));
            check(top.insertItem(0,raw,true).isEmpty()&&((net.minecraft.world.Container)be).getItem(0).isEmpty(),"kaleidoscope tray automation: native top simulation accepts but cannot mutate physical inventory or contributor state");
            check(top.insertItem(0,raw,false).isEmpty()&&((net.minecraft.world.Container)be).getItem(0).getCount()==2,"kaleidoscope tray automation: native actual top capability accepts two unknown-supplier inputs");
            check(down.extractItem(0,1,false).isEmpty(),"kaleidoscope tray automation: actual downward native capability refuses unfinished ingredients");
            ((int[])field(be,"processingProgress"))[0]=1800-19;kaleidoscopeTrayStep(level,be);var ready=((net.minecraft.world.Container)be).getItem(0);
            var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(ready).getCompound(ProductionTracker.PENDING));
            check(ready.is(net.minecraft.world.item.Items.DRIED_KELP)&&ready.getCount()==2&&batch.contributors().isEmpty()&&IngredientProvenance.sources(ready).contains("minecraft:carrot"),"kaleidoscope tray automation: native completion retains actual upstream source without inventing a nearby-player supplier");
            var simulated=down.extractItem(0,1,true);check(simulated.getCount()==1&&((net.minecraft.world.Container)be).getItem(0).getCount()==2,"kaleidoscope tray automation: native completed extraction simulation cannot consume a physical serving");
            var extracted=down.extractItem(0,1,false);check(extracted.getCount()==1&&((net.minecraft.world.Container)be).getItem(0).getCount()==1&&com.chi__you.cuisinejournal.data.StackData.read(extracted).contains(ProductionTracker.PENDING),"kaleidoscope tray automation: actual downward extraction carries exactly one original pending physical serving");
            var drops=net.minecraft.world.level.block.Block.getDrops(be.getBlockState(),level,pos,be,player,ItemStack.EMPTY);var food=drops.stream().filter(item->item.is(net.minecraft.world.item.Items.DRIED_KELP)).toList();
            check(food.size()==1&&food.getFirst().getCount()==1&&ItemStack.isSameItemSameComponents(food.getFirst(),((net.minecraft.world.Container)be).getItem(0))&&profile.save().equals(before),"kaleidoscope tray automation: native block-drop calculation preserves the one actual remaining stack and never awards cooking credit");
        }finally{level.setWeatherParameters(0,6000,rain,thunder);level.setRainLevel(rainLevel);level.setThunderLevel(thunderLevel);level.removeBlock(pos,false);}
    }
    private void kaleidoscopeUse(ServerLevel level,ServerPlayer player,BlockEntity be){
        var pos=be.getBlockPos();
        check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false)).consumesAction(),"kaleidoscope: actual native item-phase block interaction succeeds");
    }
    private void kaleidoscopeSingleStations(ServerLevel level,ServerPlayer player)throws Exception {
        var previous=player.position();var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        var mill=station(level,"kaleidoscope_cookery:millstone",94);var spit=station(level,"kaleidoscope_cookery:shawarma_spit",95);
        var driver=java.util.Objects.requireNonNull(net.minecraft.world.entity.EntityType.COW.create(level));driver.setPos(mill.getBlockPos().getCenter().add(2,0,0));level.addFreshEntity(driver);driver.tickCount=1;
        try{
            player.getInventory().clearContent();player.setPos(mill.getBlockPos().getCenter().add(2,0,0));player.setHealth(player.getMaxHealth());player.fallDistance=0;
            var wheat=new ItemStack(net.minecraft.world.item.Items.WHEAT,3);
            // Seed the obsolete on-disk format directly; the new writer rejects non-foods.
            var oldStamp=new net.minecraft.nbt.CompoundTag();oldStamp.putInt("stars",3);oldStamp.putBoolean("perfect",true);
            com.chi__you.cuisinejournal.data.StackData.put(wheat,MealStamp.ROOT,oldStamp);
            IngredientProvenance.sources(wheat,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));
            var before=profile.save();player.setItemInHand(InteractionHand.MAIN_HAND,wheat);kaleidoscopeUse(level,player,mill);
            check(wheat.isEmpty()&&((ItemStack)field(mill,"input")).getCount()==3,"kaleidoscope millstone: native split consumes exactly the supplied amount");
            int wait=((Number)field(mill,"progress")).intValue();kaleidoscopeTick(level,mill);
            check(((Number)field(mill,"progress")).intValue()==wait,"kaleidoscope millstone: unbound native station cannot progress or gain passive bonus");
            call(mill,"bindEntity",player);check(!Boolean.TRUE.equals(call(mill,"hasEntity")),"kaleidoscope millstone: actual host player blacklist remains enforced");
            call(mill,"bindEntity",driver);set(mill,"progress",20);kaleidoscopeTick(level,mill);
            check(((Number)field(mill,"progress")).intValue()==18,"kaleidoscope millstone: actual bound native wait decreases by two without changing entity rotation speed; progress="+field(mill,"progress")+", bound="+call(mill,"hasEntity")+", alive="+player.isAlive()+", wall="+player.isInWall()+", rate="+com.chi__you.cuisinejournal.tracking.KaleidoscopeSpeed.extra(mill));
            kaleidoscopeTimerPolicies(level,player,mill,"progress");
            var millData=mill.saveWithFullMetadata(level.registryAccess());var restoredMill=BlockEntity.loadStatic(mill.getBlockPos(),mill.getBlockState(),millData,level.registryAccess());
            check(restoredMill!=null&&restoredMill.getPersistentData().equals(mill.getPersistentData()),"kaleidoscope millstone: native BE codec preserves actual ingredient ledger");
            level.setBlockEntity(restoredMill);mill=restoredMill;call(mill,"bindEntity",driver);set(mill,"progress",1);kaleidoscopeTick(level,mill);
            var outputs=(net.neoforged.neoforge.items.IItemHandler)call(mill,"getOutputs");var flour=outputs.getStackInSlot(0);
            check(flour.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("kaleidoscope_cookery:flour")))&&flour.getCount()==3,"kaleidoscope millstone: native installed recipe yields exactly three flour");
            check(IngredientProvenance.sources(flour)!=null&&IngredientProvenance.sources(flour).containsAll(List.of("minecraft:wheat","minecraft:apple"))&&MealStamp.read(flour)==null&&!com.chi__you.cuisinejournal.data.StackData.read(flour).contains(MealStamp.ROOT)&&!com.chi__you.cuisinejournal.food.KaleidoscopeFood.quality(flour)&&profile.save().equals(before),"kaleidoscope millstone: non-edible flour retains actual sources without copying legacy quality or granting cooking rewards; result="+flour.saveOptional(level.registryAccess()));
            var holder=level.getRecipeManager().byKey(ResourceLocation.parse("kaleidoscope_cookery:millstone/oil_from_seeds")).orElseThrow();
            var nativeOutputs=(List<?>)call(holder.value(),"results");
            check(BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType())==null&&ResourceLocation.parse("kaleidoscope_cookery:millstone").equals(com.chi__you.cuisinejournal.recipe.RecipeClassifier.typeId(holder.value())),"kaleidoscope millstone: actual unregistered host recipe type is identified only by its matching registered native serializer");
            check(com.chi__you.cuisinejournal.recipe.RecipeClassifier.outputs(holder,level.registryAccess()).size()==nativeOutputs.stream().filter(row->{var chance=com.chi__you.cuisinejournal.compat.HostReflection.invoke(row,"chance");return chance instanceof Number n&&n.doubleValue()>0;}).count(),"kaleidoscope millstone: catalogue reads every possible native random output, not only its preview");
            player.setPos(spit.getBlockPos().getCenter());player.getInventory().clearContent();
            var beef=new ItemStack(net.minecraft.world.item.Items.BEEF,2);IngredientProvenance.sources(beef,List.of(new ItemStack(net.minecraft.world.item.Items.CARROT)));var rawBeef=beef.copy();
            player.setItemInHand(InteractionHand.MAIN_HAND,beef);kaleidoscopeUse(level,player,spit);
            check(player.getMainHandItem().isEmpty()&&((ItemStack)field(spit,"cookingItem")).getCount()==2&&((ItemStack)field(spit,"cookedItem")).is(net.minecraft.world.item.Items.COOKED_BEEF),"kaleidoscope spit: native insertion consumes two beef and creates only the host's early cooked preview");
            check((!com.chi__you.cuisinejournal.data.StackData.has((ItemStack)field(spit,"cookedItem"))||!com.chi__you.cuisinejournal.data.StackData.read((ItemStack)field(spit,"cookedItem")).contains(ProductionTracker.PENDING))&&profile.save().equals(before),"kaleidoscope spit: early native cooked preview has no production credit or progression");
            int duration=((Number)field(spit,"cookTime")).intValue();kaleidoscopeTick(level,spit);
            check(((Number)field(spit,"cookTime")).intValue()==duration,"kaleidoscope spit: native unpowered ticker does not cook or accelerate");
            kaleidoscopeUse(level,player,spit);check(ItemStack.isSameItemSameComponents(player.getMainHandItem(),rawBeef)&&player.getMainHandItem().getCount()==2&&profile.save().equals(before),"kaleidoscope spit: early retrieval returns original raw components without quality reroll or rewards");
            kaleidoscopeUse(level,player,spit);level.setBlock(spit.getBlockPos(),spit.getBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED,true),2);
            kaleidoscopeTick(level,spit);check(((Number)field(spit,"cookTime")).intValue()==duration-2,"kaleidoscope spit: powered native passive wait accelerates exactly once");
            kaleidoscopeTimerPolicies(level,player,spit,"cookTime");
            var saved=spit.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(spit.getBlockPos(),spit.getBlockState(),saved,level.registryAccess());
            check(restored!=null&&restored.getPersistentData().equals(spit.getPersistentData()),"kaleidoscope spit: native BE codec preserves in-progress native components and input ownership");level.setBlockEntity(restored);spit=restored;
            set(spit,"cookTime",1);kaleidoscopeTick(level,spit);var cooked=(ItemStack)field(spit,"cookedItem");
            var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(cooked).getCompound(ProductionTracker.PENDING));
            check(batch.count()==2&&batch.belongsTo(player.getUUID())&&IngredientProvenance.sources(cooked).contains("minecraft:carrot")&&profile.save().equals(before),"kaleidoscope spit: actual completed wait creates one exact two-serving authored batch without early experience");
            player.setHealth(player.getMaxHealth());kaleidoscopeUse(level,player,spit);quality(player,player.getMainHandItem(),"kaleidoscope spit direct hand");
            check(player.getMainHandItem().getCount()==2&&((ItemStack)field(spit,"cookedItem")).isEmpty(),"kaleidoscope spit: direct native hand delivery clears actual batch exactly once");
            var claimed=profile.save();check(!Boolean.TRUE.equals(call(spit,"onTakeCookedItem",level,player))&&profile.save().equals(claimed),"kaleidoscope spit: empty native take cannot grant duplicate progression");
            player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.BEEF));kaleidoscopeUse(level,player,spit);set(spit,"cookTime",1);kaleidoscopeTick(level,spit);
            for(int slot=0;slot<36;slot++)player.getInventory().setItem(slot,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));
            var beforeFull=profile.save();ejected.clear();capturingEjection=true;try{kaleidoscopeUse(level,player,spit);}finally{capturingEjection=false;}
            var drops=ejected.stream().filter(entity->entity.getItem().is(net.minecraft.world.item.Items.COOKED_BEEF)).toList();
            check(drops.size()==1&&com.chi__you.cuisinejournal.data.StackData.read(drops.getFirst().getItem()).contains(ProductionTracker.PENDING)&&profile.save().equals(beforeFull),"kaleidoscope spit: full inventory native overflow retains pending production without premature claim");
            player.getInventory().setItem(5,ItemStack.EMPTY);var drop=drops.getFirst();drop.setPickUpDelay(0);drop.playerTouch(player);
            check(drop.isRemoved()&&!profile.save().equals(beforeFull),"kaleidoscope spit: actual later entity pickup claims the accepted authored result");
            var afterPickup=profile.save();drop.playerTouch(player);check(profile.save().equals(afterPickup),"kaleidoscope spit: consumed dropped entity cannot award a second time");
            kaleidoscopeOutputPolicies(level,player,spit);
        }finally{driver.discard();player.setPos(previous);player.getInventory().clearContent();level.removeBlock(mill.getBlockPos(),false);level.removeBlock(spit.getBlockPos(),false);}
    }
    private void kaleidoscopeTimerPolicies(ServerLevel level,ServerPlayer player,BlockEntity be,String timer)throws Exception {
        var rollback=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();var current=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");current.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);
        try{
            check(original!=null,"kaleidoscope: actual station has an explicit capability definition");
            for(String disabled:List.of("timed_processing","station","adapter","recipe_type")){
                rollback.run();var caps=new java.util.HashSet<>(original.capabilities());if(disabled.equals("timed_processing"))caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING);
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,!disabled.equals("station"),disabled.equals("adapter")?com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Adapter.FURNACE:original.adapter(),original.method(),caps,disabled.equals("recipe_type")?java.util.Set.of(ResourceLocation.withDefaultNamespace("smelting")):original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                int before=((Number)field(be,timer)).intValue();kaleidoscopeTick(level,be);check(((Number)field(be,timer)).intValue()==before-1,"kaleidoscope: live "+id+" "+disabled+" disable preserves native -1 despite cached rate");
            }
            rollback.run();int before=((Number)field(be,timer)).intValue();kaleidoscopeTick(level,be);check(((Number)field(be,timer)).intValue()==before-2,"kaleidoscope: restoring "+id+" resumes native passive -2");
        }finally{rollback.run();}
    }
    private void kaleidoscopeOutputPolicies(ServerLevel level,ServerPlayer player,BlockEntity be)throws Exception {
        var rollback=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();var current=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");current.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        try{
            for(String disabled:List.of("item_input","item_output","station","adapter","recipe_type","right_click_take")){
                rollback.run();player.getInventory().clearContent();player.setHealth(player.getMaxHealth());player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.BEEF));
                if(disabled.equals("right_click_take")){kaleidoscopeUse(level,player,be);set(be,"cookTime",1);kaleidoscopeTick(level,be);}
                var caps=new java.util.HashSet<>(original.capabilities());if(disabled.equals("item_input")||disabled.equals("item_output")||disabled.equals("right_click_take"))caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.valueOf(disabled.toUpperCase(java.util.Locale.ROOT)));
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,!disabled.equals("station"),disabled.equals("adapter")?com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Adapter.FURNACE:original.adapter(),original.method(),caps,disabled.equals("recipe_type")?java.util.Set.of(ResourceLocation.withDefaultNamespace("smelting")):original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                var before=profile.save();if(!disabled.equals("right_click_take")){kaleidoscopeUse(level,player,be);set(be,"cookTime",1);kaleidoscopeTick(level,be);}
                kaleidoscopeUse(level,player,be);var result=player.getMainHandItem();var stamp=MealStamp.read(result);
                check(result.is(net.minecraft.world.item.Items.COOKED_BEEF)&&result.getCount()==1&&(stamp==null||stamp.cookId()==null)&&profile.save().equals(before)
                        &&(!com.chi__you.cuisinejournal.data.StackData.has(result)||!com.chi__you.cuisinejournal.data.StackData.read(result).contains(ProductionTracker.PENDING)),"kaleidoscope spit: disabled "+disabled+" keeps native food and interaction but cannot grant authored cooking credit");
            }
        }finally{rollback.run();}
    }
    private void copperInsert(ServerPlayer player,BlockEntity be,int slot,ItemStack input)throws Exception {
        var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",96,player.getInventory(),player);player.containerMenu=menu;
        try{menu.setCarried(input.copy());menu.clicked(slot,0,net.minecraft.world.inventory.ClickType.PICKUP,player);check(menu.getCarried().isEmpty(),"copper pot: actual native menu accepts physical input in slot"+slot);}
        finally{menu.setCarried(ItemStack.EMPTY);menu.removed(player);player.containerMenu=player.inventoryMenu;}
    }
    private ItemStack copperTake(ServerPlayer player,BlockEntity be,boolean shift)throws Exception {
        var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",97,player.getInventory(),player);player.containerMenu=menu;
        try{player.getInventory().clearContent();menu.clicked(6,0,shift?net.minecraft.world.inventory.ClickType.QUICK_MOVE:net.minecraft.world.inventory.ClickType.PICKUP,player);return shift?player.getInventory().items.stream().filter(item->!item.isEmpty()).findFirst().orElse(ItemStack.EMPTY).copy():menu.getCarried().copy();}
        finally{menu.setCarried(ItemStack.EMPTY);menu.removed(player);player.containerMenu=player.inventoryMenu;}
    }
    private void copperPot(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"minersdelight:copper_pot",92);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Copper supplier"));
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var supplierProfile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(supplier);
        try{
            var bowl=net.minecraft.resources.ResourceLocation.withDefaultNamespace("mushroom_stew");var recipe=recipe(level,"farmersdelight:cooking/mushroom_stew");
            var converted=(ItemStack)((java.util.Optional<?>)callStatic("com.sammy.minersdelight.content.data.CupConversionDataMap","getCupVariant",recipe.getResultItem(level.registryAccess()))).orElseThrow();var cupId=BuiltInRegistries.ITEM.getKey(converted.getItem());
            check(com.chi__you.cuisinejournal.recipe.DishServingVariants.all().get(cupId)!=null&&com.chi__you.cuisinejournal.recipe.DishServingVariants.all().get(cupId).equals(bowl)&&CulinaryRegistries.current().dishIdentity(cupId).equals(CulinaryRegistries.current().dishIdentity(bowl)),"copper pot: journal cup identity follows the actually applied native NeoForge data map, not retired cup_conversion JSON");
            var nativeConversions=new java.util.HashMap<ResourceLocation,ResourceLocation>();var nativeConverter=Class.forName("com.sammy.minersdelight.content.data.CupConversionDataMap").getMethod("getCupVariant",ItemStack.class);
            for(var item:BuiltInRegistries.ITEM){var nativeVariant=(java.util.Optional<?>)nativeConverter.invoke(null,new ItemStack(item));if(nativeVariant.orElse(null) instanceof ItemStack cup&&!cup.isEmpty()&&!cup.is(item))nativeConversions.put(BuiltInRegistries.ITEM.getKey(cup.getItem()),BuiltInRegistries.ITEM.getKey(item));}
            check(!nativeConversions.isEmpty()&&com.chi__you.cuisinejournal.recipe.DishServingVariants.all().equals(nativeConversions),"copper pot: complete journal cup mapping equals all actual applied host data-map entries, including nonfood containers, with no stale legacy aliases");
            com.chi__you.cuisinejournal.recipe.DishServingVariants.reload(level.getServer().getResourceManager());check(com.chi__you.cuisinejournal.recipe.DishServingVariants.all().equals(nativeConversions),"copper pot: rebuilding cup conversion view is idempotent against authoritative native registry data");
            var inventory=(net.neoforged.neoforge.items.ItemStackHandler)call(be,"getInventory");player.getInventory().clearContent();supplier.getInventory().clearContent();
            var first=new ItemStack(net.minecraft.world.item.Items.BROWN_MUSHROOM,2);IngredientProvenance.sources(first,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));
            copperInsert(player,be,0,first);copperInsert(supplier,be,1,new ItemStack(net.minecraft.world.item.Items.RED_MUSHROOM,2));
            var before=profile.save();var supplierBefore=supplierProfile.save();copperTick(level,be);check(((Number)field(be,"cookTime")).intValue()==0&&inventory.getStackInSlot(0).getCount()==2,"copper pot: actual cold native cooking ticker consumes no input and grants no progress");
            level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(),3);
            inventory.setStackInSlot(4,new ItemStack(net.minecraft.world.item.Items.STONE,64));com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.COOKING_POT,null);copperTick(level,be);
            check(((Number)field(be,"cookTime")).intValue()==0&&inventory.getStackInSlot(0).getCount()==2,"copper pot: heated blocked native meal buffer refuses cooking without consuming ingredients");
            check(inventory.getStackInSlot(4).isEmpty()&&inventory.getStackInSlot(6).is(net.minecraft.world.item.Items.STONE)&&inventory.getStackInSlot(6).getCount()==64,"copper pot: native non-container meal transfer moves the explicit nonfood blockage to output without treating it as cooking");inventory.setStackInSlot(4,ItemStack.EMPTY);inventory.setStackInSlot(6,ItemStack.EMPTY);
            com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.COOKING_POT,null);copperTick(level,be);
            check(((Number)field(be,"cookTime")).intValue()==2&&((Number)field(be,"cookTimeTotal")).intValue()==((Number)call(recipe,"getCookTime")).intValue(),"copper pot: first real recipe tick accelerates with current holder duration even before native cookTimeTotal was initialized");
            var ledgerBefore=ledger(be).save();var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());check(restored!=null,"copper pot: actual registry-aware native device restores in-progress meal inputs");level.setBlockEntity(restored);be=restored;inventory=(net.neoforged.neoforge.items.ItemStackHandler)call(be,"getInventory");
            check(((Number)field(be,"cookTime")).intValue()==2&&ledger(be).save().equals(ledgerBefore),"copper pot: exact contributors and native wait survive BE codec roundtrip");
            int duration=((Number)call(recipe,"getCookTime")).intValue();set(be,"cookTime",duration-1);com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.COOKING_POT,null);copperTick(level,be);
            int portions=converted.getCount()+1;
            check(inventory.getStackInSlot(4).is(converted.getItem())&&inventory.getStackInSlot(4).getCount()==portions&&inventory.getStackInSlot(6).isEmpty()&&inventory.getStackInSlot(0).getCount()==1&&inventory.getStackInSlot(1).getCount()==1,"copper pot: native recipe consumes each mushroom once and applies its real cup-conversion extra serving without inventing containers; meal="+inventory.getStackInSlot(4).saveOptional(level.registryAccess())+"; output="+inventory.getStackInSlot(6).saveOptional(level.registryAccess())+"; containers="+((ItemStack)field(be,"mealContainerStack")).saveOptional(level.registryAccess())+"; input="+inventory.getStackInSlot(0)+","+inventory.getStackInSlot(1));
            var batch=ledger(be).peek(4);check(batch!=null&&batch.count()==portions&&batch.contributors().equals(java.util.Set.of(player.getUUID(),supplier.getUUID()))&&profile.save().equals(before)&&supplierProfile.save().equals(supplierBefore),"copper pot: real buffered native meal has both actual suppliers and exact portions without premature rewards");
            set(be,"cookTime",duration-1);copperTick(level,be);check(inventory.getStackInSlot(4).getCount()==portions*2&&ledger(be).peek(4).count()==portions*2,"copper pot: second native batch stacks to exact original+extra portions while retaining buffered production ledger");
            var nativeCup=inventory.getStackInSlot(4).getCraftingRemainingItem();check(nativeCup.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("minersdelight:copper_cup")))&&Boolean.TRUE.equals(call(be,"isContainerValid",nativeCup)),"copper pot: actual converted meal requires its native copper cup, not a guessed bowl");
            copperInsert(player,be,5,nativeCup.copyWithCount(2));copperTick(level,be);
            check(inventory.getStackInSlot(5).isEmpty()&&inventory.getStackInSlot(6).getCount()==2&&inventory.getStackInSlot(4).getCount()==portions*2-2&&ledger(be).peek(6).count()==2&&ledger(be).peek(4).count()==portions*2-2,"copper pot: actual stored-container path consumes two cups and moves exactly two servings/ledger from meal to output");
            var firstClaim=copperTake(player,be,false);quality(player,firstClaim,"copper native menu");check(firstClaim.getCount()==2&&ledger(be).peek(6)==null&&inventory.getStackInSlot(6).isEmpty(),"copper pot: actual native menu pickup settles exactly the accepted two physical servings");
            var claimed=profile.save();copperTake(player,be,false);check(profile.save().equals(claimed),"copper pot: empty native result pickup cannot reward twice");
            ItemStack rejected;ProductionTracker.beginBlock(player,level,pos);try{rejected=(ItemStack)call(be,"useHeldItemOnMeal",new ItemStack(net.minecraft.world.item.Items.STICK));}finally{ProductionTracker.endOperation(player);}
            check(rejected.isEmpty()&&inventory.getStackInSlot(4).getCount()==portions*2-2,"copper pot: wrong native held container cannot consume a buffered serving or ledger");
            player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,nativeCup.copyWithCount(2));var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);
            check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"copper pot: actual native held-cup block interaction executes recipe serving and inventory delivery");
            var held=player.getInventory().items.stream().filter(item->item.is(converted.getItem())).findFirst().orElseThrow();quality(player,held,"copper held native delivery");
            check(held.getCount()==1&&player.getMainHandItem().getCount()==1&&ledger(be).peek(4).count()==portions*2-3&&IngredientProvenance.sources(held).contains("minecraft:apple"),"copper pot: held-cup delivery consumes exactly one native cup/serving, retains upstream source and decrements original batch once");
            for(int slot=0;slot<36;slot++)supplier.getInventory().setItem(slot,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));supplier.setItemInHand(InteractionHand.MAIN_HAND,nativeCup.copyWithCount(2));var beforeFull=supplierProfile.save();ejected.clear();capturingEjection=true;
            try{level.getBlockState(pos).useItemOn(supplier.getMainHandItem(),level,supplier,InteractionHand.MAIN_HAND,hit);}finally{capturingEjection=false;}
            var drops=ejected.stream().filter(entity->entity.getItem().is(converted.getItem())).toList();check(drops.size()==1&&drops.getFirst().getItem().getCount()==1&&supplierProfile.save().equals(beforeFull)&&com.chi__you.cuisinejournal.data.StackData.read(drops.getFirst().getItem()).contains(ProductionTracker.PENDING)&&inventory.getStackInSlot(4).isEmpty()&&ledger(be).peek(4)==null,"copper pot: full inventory native held-cup overflow consumes final physical serving but defers unaccepted progression");
            var fixed=MealStamp.read(drops.getFirst().getItem());supplier.getInventory().clearContent();var drop=drops.getFirst();drop.setNoPickUpDelay();drop.playerTouch(supplier);var accepted=supplier.getInventory().items.stream().filter(item->item.is(converted.getItem())).findFirst().orElseThrow();quality(supplier,accepted,"copper delayed native pickup");
            check(fixed!=null&&fixed.equals(MealStamp.read(accepted))&&!supplierProfile.save().equals(beforeFull),"copper pot: delayed actual pickup preserves fixed native overflow quality and grants only accepted contribution");var once=supplierProfile.save();drop.playerTouch(supplier);check(supplierProfile.save().equals(once),"copper pot: removed serving cannot replay a second preparation");
            copperPolicies(level,player,be,recipe,nativeCup);
        }finally{capturingEjection=false;player.containerMenu=player.inventoryMenu;supplier.containerMenu=supplier.inventoryMenu;player.getInventory().clearContent();supplier.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos,false);level.removeBlock(pos.below(),false);}
    }
    private void copperLoadRecipe(ServerPlayer player,BlockEntity be,Recipe<?> recipe)throws Exception {
        var inventory=(net.neoforged.neoforge.items.ItemStackHandler)call(be,"getInventory");for(int slot=0;slot<7;slot++)inventory.setStackInSlot(slot,ItemStack.EMPTY);
        for(int slot=0;slot<recipe.getIngredients().size();slot++)copperInsert(player,be,slot,recipe.getIngredients().get(slot).getItems()[0].copyWithCount(1));
    }
    private void copperPolicies(ServerLevel level,ServerPlayer player,BlockEntity be,Recipe<?> recipe,ItemStack container)throws Exception {
        var pos=be.getBlockPos();var inventory=(net.neoforged.neoforge.items.ItemStackHandler)call(be,"getInventory");int duration=((Number)call(recipe,"getCookTime")).intValue();
        copperLoadRecipe(player,be,recipe);set(be,"cookTime",10);
        var rollback=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();var current=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");current.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);
        try{
            for(String disabled:List.of("timed_processing","station","adapter","recipe_type")){
                rollback.run();com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.COOKING_POT,null);var caps=new java.util.HashSet<>(original.capabilities());if(disabled.equals("timed_processing"))caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING);
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,!disabled.equals("station"),disabled.equals("adapter")?com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Adapter.CAMPFIRE:original.adapter(),original.method(),caps,disabled.equals("recipe_type")?java.util.Set.of(ResourceLocation.withDefaultNamespace("smelting")):original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                int before=((Number)field(be,"cookTime")).intValue();copperTick(level,be);check(((Number)field(be,"cookTime")).intValue()==before+1,"copper pot: live "+disabled+" disable preserves native+1 despite an existing speed request");
            }
            rollback.run();int before=((Number)field(be,"cookTime")).intValue();copperTick(level,be);check(((Number)field(be,"cookTime")).intValue()==before+2,"copper pot: restoring native definition resumes passive+2 without resetting the current recipe");
            var savedBefore=((Number)field(be,"cookTime")).intValue();level.removeBlock(pos.below(),false);copperTick(level,be);check(((Number)field(be,"cookTime")).intValue()==savedBefore-2,"copper pot: removed native heat source retains original cooldown-2 without speed budget influence");level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState(),3);
            set(be,"cookTime",duration-1);copperTick(level,be);int portions=inventory.getStackInSlot(4).getCount();
            var beforeLedger=ledger(be).save();var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());check(restored!=null,"copper pot: native finished buffer restores before container filling");level.setBlockEntity(restored);be=restored;inventory=(net.neoforged.neoforge.items.ItemStackHandler)call(be,"getInventory");check(ledger(be).save().equals(beforeLedger)&&inventory.getStackInSlot(4).getCount()==portions,"copper pot: finished actual BE codec retains exact meal quantities and production contributors");
            copperInsert(player,be,5,container.copyWithCount(portions));copperTick(level,be);var result=copperTake(player,be,true);quality(player,result,"copper native shift delivery");
            check(result.getCount()==portions&&inventory.getStackInSlot(4).isEmpty()&&inventory.getStackInSlot(6).isEmpty()&&ledger(be).peek(6)==null,"copper pot: actual shift-click native output delivers every accepted portion and clears both buffers exactly once");
            for(String disabled:List.of("item_input","item_output","station","recipe_type","adapter")){
                rollback.run();var caps=new java.util.HashSet<>(original.capabilities());if(disabled.equals("item_input")||disabled.equals("item_output"))caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.valueOf(disabled.toUpperCase(java.util.Locale.ROOT)));
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,!disabled.equals("station"),disabled.equals("adapter")?com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Adapter.CAMPFIRE:original.adapter(),original.method(),caps,disabled.equals("recipe_type")?java.util.Set.of(ResourceLocation.withDefaultNamespace("smelting")):original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                copperLoadRecipe(player,be,recipe);set(be,"cookTime",duration-1);copperTick(level,be);int amount=inventory.getStackInSlot(4).getCount();copperInsert(player,be,5,container.copyWithCount(amount));copperTick(level,be);var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var beforeTake=profile.save();var taken=copperTake(player,be,false);
                check(taken.getCount()==amount&&(MealStamp.read(taken)==null||MealStamp.read(taken).cookId()==null)&&profile.save().equals(beforeTake),"copper pot: disabled "+disabled+" keeps native meal and container behavior without authored cooking credit");
            }
            for(String disabled:List.of("right_click_take","container_fill","item_output")){
                rollback.run();copperLoadRecipe(player,be,recipe);set(be,"cookTime",duration-1);copperTick(level,be);int amount=inventory.getStackInSlot(4).getCount();
                var caps=new java.util.HashSet<>(original.capabilities());caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.valueOf(disabled.toUpperCase(java.util.Locale.ROOT)));var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,true,original.adapter(),original.method(),caps,original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,container.copyWithCount(2));var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var beforeTake=profile.save();
                level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false));var deniedServing=player.getInventory().items.stream().filter(item->!item.isEmpty()&&!item.is(container.getItem())).findFirst().orElseThrow();
                check(deniedServing.getCount()==1&&player.getMainHandItem().getCount()==1&&inventory.getStackInSlot(4).getCount()==amount-1&&(MealStamp.read(deniedServing)==null||MealStamp.read(deniedServing).cookId()==null)&&(!com.chi__you.cuisinejournal.data.StackData.has(deniedServing)||!com.chi__you.cuisinejournal.data.StackData.read(deniedServing).contains(ProductionTracker.PENDING))&&profile.save().equals(beforeTake),"copper pot: disabling "+disabled+" after real cooking retains native held-cup serving but cannot replay ingredient/container contributor rewards");
            }
        }finally{rollback.run();player.containerMenu=player.inventoryMenu;}
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private net.minecraft.world.level.block.state.BlockState blazierState(BlockEntity be,String heat,boolean lit){
        var property=(net.minecraft.world.level.block.state.properties.Property)be.getBlockState().getBlock().getStateDefinition().getProperty("heat");
        var value=property.getValue(heat).orElseThrow();
        return be.getBlockState().setValue(property,(Comparable)value).setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT,lit);
    }
    private void blazierTick(ServerLevel level,BlockEntity be)throws Exception {
        var ticker=((net.minecraft.world.level.block.EntityBlock)be.getBlockState().getBlock()).getTicker(level,be.getBlockState(),be.getType());
        check(ticker!=null,"blazier: actual host selects a native ticker for its current lit/heat state");
        ((net.minecraft.world.level.block.entity.BlockEntityTicker)ticker).tick(level,be.getBlockPos(),be.getBlockState(),be);
    }
    private void blazierInsert(ServerLevel level,ServerPlayer actor,BlockEntity be,ItemStack input)throws Exception {
        actor.setShiftKeyDown(false);actor.setItemInHand(InteractionHand.MAIN_HAND,input.copy());
        var pos=be.getBlockPos();var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);
        check(level.getBlockState(pos).useItemOn(actor.getMainHandItem(),level,actor,InteractionHand.MAIN_HAND,hit).consumesAction()&&actor.getMainHandItem().isEmpty(),"blazier: actual native item interaction inserts exactly one physical input");
    }
    private void blazier(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"mynethersdelight:blazier_block",87);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Blazier supplier"));
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        var observedMethod=new java.util.concurrent.atomic.AtomicReference<com.chi__you.cuisinejournal.recipe.CookingMethod>();
        com.chi__you.cuisinejournal.progression.CookingSpeed.register("port-smoke",(actor,method)->{observedMethod.set(method);return 1D;});
        try{
            for(String heat:List.of("smelting","baking","campfire","smoking")){
                ((net.minecraft.world.Clearable)be).clearContent();level.setBlock(pos,blazierState(be,heat,true),3);
                String expected=heat.equals("smelting")?"blasting":heat.equals("baking")?"smelting":heat.equals("smoking")?"smoking":"campfire_cooking";
                check(ProductionTracker.blazierMethod(be).id().equals(ResourceLocation.withDefaultNamespace(expected)),"blazier: actual native heat "+heat+" resolves to its real recipe type "+expected);
                var input=new ItemStack(heat.equals("smelting")?net.minecraft.world.item.Items.IRON_ORE:net.minecraft.world.item.Items.BEEF);
                var holder=(net.minecraft.world.item.crafting.RecipeHolder<?>)((java.util.Optional<?>)call(be,"getCookableRecipe",input)).orElseThrow();
                int duration=((Number)call(be,"getCookTimeForRecipe",holder,level.getBlockState(pos).getValue((net.minecraft.world.level.block.state.properties.EnumProperty)level.getBlockState(pos).getBlock().getStateDefinition().getProperty("heat")))).intValue();
                int multiplier=heat.equals("baking")?3:heat.equals("campfire")?1:6;
                var config=Class.forName("com.soytutta.mynethersdelight.common.MNDConfiguration").getField("BLAZIER_COOKING_TIME_MULTIPLIER").get(null);
                int nativeTime=((net.minecraft.world.item.crafting.AbstractCookingRecipe)holder.value()).getCookingTime();
                check(duration==(int)Math.max(1,nativeTime*multiplier*((Number)call(config,"get")).doubleValue()),"blazier: native per-mode/config wait multiplier remains unchanged "+heat);
                int slots=heat.equals("smelting")||heat.equals("smoking")?2:4;
                for(int slot=0;slot<slots;slot++)blazierInsert(level,slot%2==0?player:supplier,be,input);
                var items=(List<ItemStack>)call(be,"getItems");
                check(items.stream().filter(item->!item.isEmpty()).count()==slots&&!Boolean.TRUE.equals(call(be,"hasFreeSlot")),"blazier: native heat keeps exact active-slot capacity "+heat);
                player.setItemInHand(InteractionHand.MAIN_HAND,input.copy());var beforeFull=profile.save();level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false));
                check(player.getMainHandItem().getCount()==1&&profile.save().equals(beforeFull),"blazier: actual full native device rejects additional input without consuming or awarding "+heat);
                com.chi__you.cuisinejournal.progression.CookingSpeed.clear();com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.CAMPFIRE,null);
                check(observedMethod.get().id().equals(ResourceLocation.withDefaultNamespace(expected)),"blazier: real speed provider receives current native heat method, not stale default campfire context "+heat);
                var before=profile.save();ejected.clear();capturingEjection=true;try{blazierTick(level,be);}finally{capturingEjection=false;}
                check(((int[])field(be,"cookingProgress"))[0]==2&&((int[])field(be,"cookingProgress"))[slots-1]==2&&ejected.isEmpty()&&profile.save().equals(before),"blazier: only successful native recipe slots receive passive+2 without early production "+heat);
                var ledgerBefore=ledger(be).save();var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());check(restored!=null,"blazier: actual registry-aware host BE serialization restores native in-flight items "+heat);level.setBlockEntity(restored);be=restored;
                check(((int[])field(be,"cookingProgress"))[0]==2&&((int[])field(be,"cookingTime"))[0]==duration&&ledger(be).save().equals(ledgerBefore)&&ProductionTracker.blazierMethod(be).id().getPath().equals(expected),"blazier: heat/timers/exact input contributor ledger survive actual BE reload "+heat);
                com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.CAMPFIRE,null);var progress=(int[])field(be,"cookingProgress");for(int slot=0;slot<slots;slot++)progress[slot]=duration-1;
                ejected.clear();capturingEjection=true;try{blazierTick(level,be);}finally{capturingEjection=false;}
                var output=holder.value().getResultItem(level.registryAccess());
                check(ejected.stream().mapToInt(entity->entity.getItem().getCount()).sum()==slots*output.getCount()&&ejected.stream().allMatch(entity->entity.getItem().is(output.getItem()))&&((List<ItemStack>)call(be,"getItems")).stream().allMatch(ItemStack::isEmpty),"blazier: native completion ejects exact products/count and clears active input slots "+heat);
                check(profile.save().equals(before),"blazier: offline contributors receive no unaccepted progression at automatic output "+heat);
                if(!heat.equals("smelting")){
                    var amounts=new java.util.HashMap<java.util.UUID,Integer>();
                    for(var entity:List.copyOf(ejected)){var actual=entity.getItem();var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(actual).getCompound(ProductionTracker.PENDING));
                        check(batch.count()==actual.getCount()&&batch.method().equals("minecraft:"+expected)&&batch.contributors().size()==1,"blazier: actual heat selects precise production method and one true supplier for each independent output "+heat);
                        var owner=batch.contributors().iterator().next();var actor=owner.equals(player.getUUID())?player:supplier;actor.getInventory().clearContent();entity.setNoPickUpDelay();entity.playerTouch(actor);
                        var taken=actor.getInventory().items.stream().filter(item->item.is(output.getItem())).findFirst().orElseThrow();quality(actor,taken,"blazier "+heat);amounts.merge(owner,taken.getCount(),Integer::sum);
                        var actorProfile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(actor);var once=actorProfile.save();entity.playerTouch(actor);check(actorProfile.save().equals(once),"blazier: removed actual output pickup cannot grant a second preparation "+heat);
                    }
                    check(amounts.getOrDefault(player.getUUID(),0)==slots/2&&amounts.getOrDefault(supplier.getUUID(),0)==slots/2,"blazier: both real input suppliers receive exactly their own half of produced servings "+heat);
                }else check(ejected.stream().allMatch(entity->MealStamp.read(entity.getItem())==null),"blazier: actual blast-produced iron is not given fabricated food quality");
                player.getInventory().clearContent();supplier.getInventory().clearContent();
            }
            blazierEdges(level,player,be);
            blazierPolicies(level,player,be);
            blazierDelivery(level,player,supplier,be);
        }finally{com.chi__you.cuisinejournal.progression.CookingSpeed.register("port-smoke",(actor,method)->1D);capturingEjection=false;player.setShiftKeyDown(false);supplier.setShiftKeyDown(false);player.getInventory().clearContent();supplier.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos,false);}
    }
    private void blazierEdges(ServerLevel level,ServerPlayer player,BlockEntity be)throws Exception {
        var pos=be.getBlockPos();level.setBlock(pos,blazierState(be,"campfire",true),3);
        var raw=new ItemStack(net.minecraft.world.item.Items.BEEF);new MealStamp(3,true,5,java.util.UUID.randomUUID(),"Unfinished original author").write(raw);raw.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Returned native blazier input"));
        for(int slot=0;slot<4;slot++)blazierInsert(level,player,be,raw);var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var before=profile.save();
        var progress=(int[])field(be,"cookingProgress");java.util.Arrays.fill(progress,12);level.setBlock(pos,blazierState(be,"campfire",false),3);
        com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.CAMPFIRE,null);blazierTick(level,be);
        check(progress[0]==10&&progress[3]==10&&profile.save().equals(before),"blazier: actual extinguished ticker keeps native cooldown-2 even with cooking-speed request");
        level.setBlock(pos,blazierState(be,"smoking",true),3);ejected.clear();capturingEjection=true;try{blazierTick(level,be);}finally{capturingEjection=false;}
        check(ejected.size()==2&&ejected.stream().allMatch(entity->ItemStack.isSameItemSameComponents(entity.getItem(),raw))&&profile.save().equals(before),"blazier: native four-to-two slot reduction returns two exact unfinished items with original name/foreign perfect stamp and no new production credit");
        player.setShiftKeyDown(true);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);ejected.clear();capturingEjection=true;
        try{check(level.getBlockState(pos).useWithoutItem(level,player,new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false)).consumesAction(),"blazier: actual native sneak interaction lowers final heat/extinguishes device");}finally{capturingEjection=false;player.setShiftKeyDown(false);}
        var returned=ejected.stream().filter(entity->entity.getItem().is(raw.getItem())).toList();
        check(returned.size()==2&&returned.stream().allMatch(entity->ItemStack.isSameItemSameComponents(entity.getItem(),raw))&&!level.getBlockState(pos).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)&&((List<ItemStack>)call(be,"getItems")).stream().allMatch(ItemStack::isEmpty)&&profile.save().equals(before),"blazier: native manual heat decrease returns all remaining raw items, preserves complete components and grants no cooking rewards");
    }
    private void blazierPolicies(ServerLevel level,ServerPlayer player,BlockEntity be)throws Exception {
        var pos=be.getBlockPos();level.setBlock(pos,blazierState(be,"campfire",true),3);blazierInsert(level,player,be,new ItemStack(net.minecraft.world.item.Items.BEEF));
        var progress=(int[])field(be,"cookingProgress");progress[0]=5;var before=ledger(be).save();level.setBlock(pos,blazierState(be,"smelting",true),3);
        com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.CAMPFIRE,null);ejected.clear();capturingEjection=true;try{blazierTick(level,be);}finally{capturingEjection=false;}
        check(progress[0]==5&&ejected.isEmpty()&&ledger(be).save().equals(before),"blazier: wrong-heat input with no valid blast recipe never receives extra progress, output or contributor consumption");
        level.setBlock(pos,blazierState(be,"campfire",true),3);
        var rollback=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();var current=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");current.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);
        try{
            for(String disabled:List.of("timed_processing","station","adapter","recipe_type")){
                rollback.run();com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.CAMPFIRE,null);
                var caps=new java.util.HashSet<>(original.capabilities());if(disabled.equals("timed_processing"))caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING);
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,!disabled.equals("station"),disabled.equals("adapter")?com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Adapter.COOKING_POT:original.adapter(),original.method(),caps,disabled.equals("recipe_type")?java.util.Set.of(ResourceLocation.withDefaultNamespace("blasting")):original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                int value=progress[0];blazierTick(level,be);check(progress[0]==value+1,"blazier: live "+disabled+" disable overrides existing speed request and retains native+1");
            }
            rollback.run();int value=progress[0];blazierTick(level,be);check(progress[0]==value+2,"blazier: restored live definition resumes passive+2 on actual valid recipe without rebuilding device");
            ((net.minecraft.world.Clearable)be).clearContent();
            for(String disabled:List.of("item_input","item_output","direct_drop","station","recipe_type","adapter")){
                rollback.run();var caps=new java.util.HashSet<>(original.capabilities());if(List.of("item_input","item_output","direct_drop").contains(disabled))caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.valueOf(disabled.toUpperCase(java.util.Locale.ROOT)));
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,!disabled.equals("station"),disabled.equals("adapter")?com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Adapter.COOKING_POT:original.adapter(),original.method(),caps,disabled.equals("recipe_type")?java.util.Set.of(ResourceLocation.withDefaultNamespace("blasting")):original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                blazierInsert(level,player,be,new ItemStack(net.minecraft.world.item.Items.BEEF));var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var saved=profile.save();progress[0]=((int[])field(be,"cookingTime"))[0]-1;
                ejected.clear();capturingEjection=true;try{blazierTick(level,be);}finally{capturingEjection=false;}
                check(ejected.size()==1&&ejected.getFirst().getItem().is(net.minecraft.world.item.Items.COOKED_BEEF),"blazier: live "+disabled+" policy retains one native physical cooked product");
                var output=ejected.getFirst().getItem();
                check((MealStamp.read(output)==null||MealStamp.read(output).cookId()==null)&&(!com.chi__you.cuisinejournal.data.StackData.has(output)||!com.chi__you.cuisinejournal.data.StackData.read(output).contains(ProductionTracker.PENDING))&&profile.save().equals(saved),"blazier: disabled "+disabled+" grants no authored food quality, cooking XP or replayable pending credit");
                ejected.getFirst().discard();
            }
        }finally{rollback.run();capturingEjection=false;}
    }
    private void blazierDelivery(ServerLevel level,ServerPlayer player,ServerPlayer supplier,BlockEntity be)throws Exception {
        var pos=be.getBlockPos();((net.minecraft.world.Clearable)be).clearContent();level.setBlock(pos,blazierState(be,"campfire",true),3);
        var firstInput=new ItemStack(net.minecraft.world.item.Items.BEEF);IngredientProvenance.sources(firstInput,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));
        var secondInput=new ItemStack(net.minecraft.world.item.Items.BEEF);IngredientProvenance.sources(secondInput,List.of(new ItemStack(net.minecraft.world.item.Items.CARROT)));
        blazierInsert(level,player,be,firstInput);blazierInsert(level,supplier,be,secondInput);var staggered=(int[])field(be,"cookingProgress");staggered[0]=0;staggered[1]=((int[])field(be,"cookingTime"))[1]-1;
        ejected.clear();capturingEjection=true;try{blazierTick(level,be);}finally{capturingEjection=false;}
        check(ejected.size()==1,"blazier: identical-output stagger fixture completes only the later native input slot");
        var later=ejected.getFirst().getItem();var laterBatch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(later).getCompound(ProductionTracker.PENDING));
        check(laterBatch.contributors().equals(java.util.Set.of(supplier.getUUID()))&&IngredientProvenance.sources(later).contains("minecraft:carrot")&&!IngredientProvenance.sources(later).contains("minecraft:apple"),"blazier: identical-output later-slot completion uses its own exact supplier/source instead of an earlier unfinished matching input");
        ejected.getFirst().discard();staggered[0]=((int[])field(be,"cookingTime"))[0]-1;ejected.clear();capturingEjection=true;try{blazierTick(level,be);}finally{capturingEjection=false;}
        var earlier=ejected.getFirst().getItem();var earlierBatch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(earlier).getCompound(ProductionTracker.PENDING));
        check(earlierBatch.contributors().equals(java.util.Set.of(player.getUUID()))&&IngredientProvenance.sources(earlier).contains("minecraft:apple")&&!IngredientProvenance.sources(earlier).contains("minecraft:carrot"),"blazier: earlier input retains its own contribution after another identical recipe has already emitted");ejected.getFirst().discard();
        ((net.minecraft.world.Clearable)be).clearContent();
        var input=new ItemStack(net.minecraft.world.item.Items.CHICKEN);IngredientProvenance.sources(input,List.of(new ItemStack(net.minecraft.world.item.Items.CARROT)));
        blazierInsert(level,player,be,input);blazierInsert(level,supplier,be,new ItemStack(net.minecraft.world.item.Items.BEEF));var times=(int[])field(be,"cookingTime");var progress=(int[])field(be,"cookingProgress");progress[0]=times[0]-1;progress[1]=times[1]-1;
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var before=profile.save();
        @SuppressWarnings("unchecked") var online=(Map<java.util.UUID,ServerPlayer>)field(level.getServer().getPlayerList(),"playersByUUID");var prior=online.put(player.getUUID(),player);ejected.clear();capturingEjection=true;
        try{
            check(level.getServer().getPlayerList().getPlayer(player.getUUID())==player&&level.getServer().getPlayerList().getPlayer(supplier.getUUID())==null,"blazier: test-only exact online lookup distinguishes one fake cook from offline supplier, not a network-login claim");
            blazierTick(level,be);
        }finally{capturingEjection=false;if(prior==null)online.remove(player.getUUID());else online.put(player.getUUID(),prior);}
        var onlineFood=ejected.stream().filter(entity->entity.getItem().is(net.minecraft.world.item.Items.COOKED_CHICKEN)).findFirst().orElseThrow();
        var offlineFood=ejected.stream().filter(entity->entity.getItem().is(net.minecraft.world.item.Items.COOKED_BEEF)).findFirst().orElseThrow();
        check(!profile.save().equals(before)&&MealStamp.read(onlineFood.getItem())!=null&&player.getUUID().equals(MealStamp.read(onlineFood.getItem()).cookId())&&!com.chi__you.cuisinejournal.data.StackData.read(onlineFood.getItem()).contains(ProductionTracker.PENDING)&&IngredientProvenance.sources(onlineFood.getItem()).contains("minecraft:carrot"),"blazier: existing online-maker immediate-output exception settles only actual native product and keeps complete ingredient source");
        var after=profile.save();player.getInventory().clearContent();onlineFood.setNoPickUpDelay();onlineFood.playerTouch(player);check(profile.save().equals(after),"blazier: actual pickup of already-immediately-settled output cannot grant duplicate progression");
        var supplierProfile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(supplier);var beforeFull=supplierProfile.save();supplier.getInventory().clearContent();for(int slot=0;slot<36;slot++)supplier.getInventory().setItem(slot,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));
        offlineFood.setNoPickUpDelay();offlineFood.playerTouch(supplier);
        check(!offlineFood.isRemoved()&&offlineFood.getItem().getCount()==1&&com.chi__you.cuisinejournal.data.StackData.read(offlineFood.getItem()).contains(ProductionTracker.PENDING)&&supplierProfile.save().equals(beforeFull),"blazier: full native inventory leaves offline supplier's physical serving pending without unaccepted credit");
        var fixed=MealStamp.read(offlineFood.getItem());supplier.getInventory().clearContent();offlineFood.playerTouch(supplier);var accepted=supplier.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.COOKED_BEEF)).findFirst().orElseThrow();quality(supplier,accepted,"blazier delayed native pickup");
        check(fixed!=null&&fixed.equals(MealStamp.read(accepted))&&!supplierProfile.save().equals(beforeFull)&&profile.save().equals(after),"blazier: later accepted offline product keeps fixed failed-pickup quality and settles correct supplier only once");
        var once=supplierProfile.save();offlineFood.playerTouch(supplier);check(supplierProfile.save().equals(once),"blazier: delayed removed serving cannot replay a second preparation");
    }
    private void festiveChicken(ServerLevel level,ServerPlayer player)throws Exception {
        var support=new BlockPos(172,179,8);var pos=support.above();var previous=player.position();player.setPos(pos.getCenter());
        var other=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Festive guest"));
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var otherProfile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(other);
        var wholeId=com.chi__you.foodinteractions.FestiveServings.whole();var servingId=com.chi__you.foodinteractions.FestiveServings.portion();
        var originalMode=player.gameMode.getGameModeForPlayer();
        try{
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);player.getInventory().clearContent();other.getInventory().clearContent();
            var whole=new ItemStack(BuiltInRegistries.ITEM.get(wholeId));var stamp=new MealStamp(4,true,5,other.getUUID(),"Original festive cook");stamp.write(whole);
            check(!whole.isEmpty()&&com.chi__you.cuisinejournal.recipe.PlacedServingRelations.read().stream().anyMatch(relation->relation.whole().equals(wholeId)&&relation.serving().equals(servingId)&&relation.count()==4),"festive chicken: actual native four-bowl event relation exists independently of missing host crafting recipe");
            festiveRecipe(level,player);
            level.setBlock(support.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);level.setBlock(support,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);level.setBlock(pos,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
            player.setItemInHand(InteractionHand.MAIN_HAND,whole.copy());var before=profile.cookingXp();
            festiveClick(level,player,support,InteractionHand.MAIN_HAND);check(player.getMainHandItem().getCount()==1&&level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.STONE)&&profile.cookingXp()==before,"festive chicken: actual native event refuses occupied placement without consuming the authored whole");
            level.removeBlock(pos,false);
            var canceled=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,support,new net.minecraft.world.phys.BlockHitResult(support.getCenter(),net.minecraft.core.Direction.UP,support,false));canceled.setCanceled(true);NeoForge.EVENT_BUS.post(canceled);
            check(level.getBlockState(pos).isAir()&&ItemStack.matches(player.getMainHandItem(),whole),"festive chicken: canceled actual NeoForge event cannot place or consume the authored whole");
            festiveClick(level,player,support,InteractionHand.OFF_HAND);check(level.getBlockState(pos).isAir()&&ItemStack.matches(player.getMainHandItem(),whole),"festive chicken: second-hand native event is ignored rather than placing the main-hand whole twice");
            festiveClick(level,player,support,InteractionHand.MAIN_HAND);
            check(player.getMainHandItem().isEmpty()&&BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString().equals("festive_delight:festive_chicken_stage_0"),"festive chicken: actual native right-click event consumes exactly one physical whole and places four-serving stage0");
            var placed=level.getBlockState(pos);var stored=festiveLedger(level);
            for(int stage=0;stage<4;stage++){var block=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("festive_delight:festive_chicken_stage_"+stage));var displays=com.chi__you.foodinteractions.FestiveServings.displays(block);
                check(displays.size()==1&&displays.getFirst().source().equals(wholeId)&&displays.getFirst().output().equals(servingId)&&displays.getFirst().count()==1&&displays.getFirst().input().getAsJsonObject().get("item").getAsString().equals("minecraft:bowl"),"festive chicken: actual native stage"+stage+" has one bowl-serving display with canonical whole source");}
            check(stored.getList("meals",10).stream().map(value->(net.minecraft.nbt.CompoundTag)value).anyMatch(row->row.getLong("pos")==pos.asLong()&&row.getCompound("batch").getInt("count")==4&&row.getCompound("stamp").getUUID("cook").equals(other.getUUID())),"festive chicken: placement event records exactly four servings and the original foreign cook, not the placer");
            reloadFestiveLedger(level);var results=new ArrayList<ItemStack>();long playerXp=profile.cookingXp(),otherXp=otherProfile.cookingXp();
            long preparations=profile.meals().values().stream().mapToLong(com.chi__you.cuisinejournal.culinary.MealRecord::prepared).sum()+otherProfile.meals().values().stream().mapToLong(com.chi__you.cuisinejournal.culinary.MealRecord::prepared).sum();
            for(int index=0;index<4;index++){
                var actor=index%2==0?player:other;actor.getInventory().clearContent();actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.STICK));var state=level.getBlockState(pos);
                festiveClick(level,actor,pos,InteractionHand.MAIN_HAND);check(level.getBlockState(pos).equals(state)&&actor.getMainHandItem().is(net.minecraft.world.item.Items.STICK),"festive chicken: native stage"+index+" ignores wrong serving utensil without spending a portion");
                actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.BOWL,2));festiveClick(level,actor,pos,InteractionHand.OFF_HAND);
                check(level.getBlockState(pos).equals(state)&&actor.getMainHandItem().getCount()==2,"festive chicken: offhand event at stage"+index+" cannot duplicate main-hand bowl serving");
                festiveClick(level,actor,pos,InteractionHand.MAIN_HAND);
                var portions=actor.getInventory().items.stream().filter(item->BuiltInRegistries.ITEM.getKey(item.getItem()).equals(servingId)).toList();
                check(portions.stream().mapToInt(ItemStack::getCount).sum()==1&&actor.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.BOWL)).mapToInt(ItemStack::getCount).sum()==1,"festive chicken: actual event stage"+index+" exchanges exactly one native bowl for one physical serving");
                var portion=portions.getFirst().copy();results.add(portion);check(stamp.equals(MealStamp.read(portion)),"festive chicken: stage"+index+" keeps foreign author/perfect/star cap without reroll when another player takes it");
                String next=index==3?"festive_chicken_stage_leftover":"festive_chicken_stage_"+(index+1);
                check(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).equals(ResourceLocation.parse("festive_delight:"+next)),"festive chicken: actual event advances to exact native next block "+next);
                int remaining=4-index-1;var rows=festiveLedger(level).getList("meals",10);var row=rows.stream().map(value->(net.minecraft.nbt.CompoundTag)value).filter(value->value.getLong("pos")==pos.asLong()).findFirst();
                check(remaining==0?row.isEmpty():row.isPresent()&&row.get().getCompound("batch").getInt("count")==remaining&&row.get().getString("block").equals("festive_delight:"+next),"festive chicken: actual delivery consumes exactly one inherited portion and transitions persistent stage identity");
                check(profile.cookingXp()==playerXp&&otherProfile.cookingXp()==otherXp,"festive chicken: merely dividing an already cooked whole grants neither player fresh cooking XP");
                if(index==1)reloadFestiveLedger(level);
            }
            player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.BOWL));festiveClick(level,player,pos,InteractionHand.MAIN_HAND);
            check(player.getMainHandItem().is(net.minecraft.world.item.Items.BOWL)&&player.getInventory().items.stream().noneMatch(item->BuiltInRegistries.ITEM.getKey(item.getItem()).equals(servingId))&&com.chi__you.foodinteractions.FestiveServings.remaining(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))==0&&com.chi__you.foodinteractions.FestiveServings.displays(level.getBlockState(pos).getBlock()).isEmpty(),"festive chicken: native carcass cannot create or advertise a fifth bowl or residual food portion");
            level.removeBlock(pos,false);player.setItemInHand(InteractionHand.MAIN_HAND,whole.copy());festiveClick(level,player,support,InteractionHand.MAIN_HAND);
            for(int slot=0;slot<36;slot++)player.getInventory().setItem(slot,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.BOWL,2));ejected.clear();capturingEjection=true;
            try{festiveClick(level,player,pos,InteractionHand.MAIN_HAND);}finally{capturingEjection=false;}
            var drops=ejected.stream().filter(entity->BuiltInRegistries.ITEM.getKey(entity.getItem().getItem()).equals(servingId)).toList();
            check(drops.size()==1&&drops.getFirst().getItem().getCount()==1&&stamp.equals(MealStamp.read(drops.getFirst().getItem()))&&player.getMainHandItem().getCount()==1,"festive chicken: full inventory native helper drops one correctly inherited bowl and consumes exactly one container");
            check(com.chi__you.foodinteractions.FestiveServings.remaining(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))==3&&profile.cookingXp()==playerXp&&otherProfile.cookingXp()==otherXp,"festive chicken: overflow still spends exactly one of four physical servings without new cooking rewards");
            player.getInventory().clearContent();var drop=drops.getFirst();drop.setNoPickUpDelay();drop.playerTouch(player);var retrieved=player.getInventory().items.stream().filter(item->BuiltInRegistries.ITEM.getKey(item.getItem()).equals(servingId)).findFirst().orElseThrow();
            check(stamp.equals(MealStamp.read(retrieved))&&profile.cookingXp()==playerXp,"festive chicken: real later overflow pickup preserves fixed original quality and cannot grant cooking XP");
            level.removeBlock(pos,false);player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(BuiltInRegistries.ITEM.get(wholeId)));festiveClick(level,player,support,InteractionHand.MAIN_HAND);
            check(com.chi__you.foodinteractions.FestiveServings.remaining(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))==4&&festiveLedger(level).getList("meals",10).stream().map(value->(net.minecraft.nbt.CompoundTag)value).noneMatch(row->row.getLong("pos")==pos.asLong()),"festive chicken: immediate same-position unstamped replacement cannot inherit a destroyed whole's pending cleanup record");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.BOWL));festiveClick(level,player,pos,InteractionHand.MAIN_HAND);
            var plain=player.getInventory().items.stream().filter(item->BuiltInRegistries.ITEM.getKey(item.getItem()).equals(servingId)).findFirst().orElseThrow();
            check(MealStamp.read(plain)==null&&profile.cookingXp()==playerXp&&otherProfile.cookingXp()==otherXp,"festive chicken: original unstamped whole serves unstamped native food without minting the collector as cook");
            check(preparations==profile.meals().values().stream().mapToLong(com.chi__you.cuisinejournal.culinary.MealRecord::prepared).sum()+otherProfile.meals().values().stream().mapToLong(com.chi__you.cuisinejournal.culinary.MealRecord::prepared).sum(),"festive chicken: four bowls, overflow and unstamped replacement never increase either player's preparation totals");
        }finally{capturingEjection=false;player.gameMode.changeGameModeForPlayer(originalMode);player.getInventory().clearContent();other.getInventory().clearContent();player.setPos(previous);com.chi__you.cuisinejournal.tracking.PlacedMealProduction.remove(level,pos);level.removeBlock(pos,false);level.removeBlock(support,false);level.removeBlock(support.below(),false);}
    }
    private void festiveRecipe(ServerLevel level,ServerPlayer player)throws Exception {
        var id=ResourceLocation.parse("festive_delight:festive_chiken_block_craft");
        var host=net.neoforged.fml.ModList.get().getModFileById("festive_delight").getFile();
        var nativeJson=com.google.gson.JsonParser.parseString(Files.readString(host.findResource("data/festive_delight/recipes/festive_chiken_block_craft.json"))).getAsJsonObject();
        var source=level.getServer().getResourceManager().getResource(ResourceLocation.parse("festive_delight:recipe/festive_chiken_block_craft.json")).orElseThrow();com.google.gson.JsonObject patched;
        try(var reader=source.openAsReader()){patched=com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();}
        check(patched.get("ingredients").equals(nativeJson.get("ingredients"))&&patched.get("type").equals(nativeJson.get("type"))&&patched.getAsJsonObject("result").get("id").equals(nativeJson.getAsJsonObject("result").get("item"))&&patched.getAsJsonObject("result").get("count").equals(nativeJson.getAsJsonObject("result").get("count")),"festive recipe: user-approved patch preserves every actual host ingredient slot, native type, output and count; only path/result field migrate");
        var holder=level.getRecipeManager().byKey(id).orElseThrow();
        check(holder.value().getIngredients().size()==9&&CulinaryRegistries.current().isPortionOf(com.chi__you.foodinteractions.FestiveServings.whole(),com.chi__you.foodinteractions.FestiveServings.portion()),"festive recipe: actual modern codec loads one nine-ingredient whole recipe and restores catalogue portion lineage");
        check(level.getRecipeManager().getRecipes().stream().filter(row->row.id().equals(id)).count()==1,"festive recipe: canonical migrated ID is registered exactly once, not a second parallel recipe");
        var pos=new BlockPos(174,180,8);level.setBlock(pos,net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState(),3);
        var menu=new net.minecraft.world.inventory.CraftingMenu(94,player.getInventory(),net.minecraft.world.inventory.ContainerLevelAccess.create(level,pos));var previous=player.containerMenu;player.containerMenu=menu;
        try{
            player.getInventory().clearContent();ProductionTracker.beginMenu(player,menu);
            try{for(int i=0;i<9;i++)menu.getSlot(i+1).set(holder.value().getIngredients().get(i).getItems()[0].copyWithCount(1));}finally{ProductionTracker.endOperation(player);}
            check(menu.getSlot(0).getItem().is(BuiltInRegistries.ITEM.get(com.chi__you.foodinteractions.FestiveServings.whole())),"festive recipe: actual native crafting menu resolves all nine original inputs to one physical whole");
            var actualInput=net.minecraft.world.item.crafting.CraftingInput.of(3,3,java.util.stream.IntStream.rangeClosed(1,9).mapToObj(i->menu.getSlot(i).getItem().copy()).toList());
            var remainders=((net.minecraft.world.item.crafting.CraftingRecipe)holder.value()).getRemainingItems(actualInput);
            menu.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,player);var output=menu.getCarried().copy();var stamp=MealStamp.read(output);
            check(output.getCount()==1&&stamp!=null&&player.getUUID().equals(stamp.cookId()),"festive recipe: native accepted result has real producing cook quality, not a synthetic fixture stamp");
            check(java.util.stream.IntStream.range(0,9).allMatch(i->ItemStack.matches(menu.getSlot(i+1).getItem(),(ItemStack)remainders.get(i)))&&player.getInventory().items.stream().allMatch(ItemStack::isEmpty),"festive recipe: actual crafting consumes each of nine physical inputs and retains exactly the host-declared rice bowls/honey bottle remainders");
            var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);long xp=profile.cookingXp();
            menu.setCarried(ItemStack.EMPTY);menu.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,player);check(menu.getCarried().isEmpty()&&profile.cookingXp()==xp,"festive recipe: depleted native crafting result cannot generate duplicate food or progression");
            menu.removed(player);player.containerMenu=previous;player.getInventory().clearContent();level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
            player.setItemInHand(InteractionHand.MAIN_HAND,output);festiveClick(level,player,pos,InteractionHand.MAIN_HAND);
            check(player.getMainHandItem().isEmpty()&&com.chi__you.foodinteractions.FestiveServings.remaining(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.above()).getBlock()))==4,"festive recipe: genuinely crafted authored whole proceeds through native placement event without a manual stamp fixture");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.BOWL,2));festiveClick(level,player,pos.above(),InteractionHand.MAIN_HAND);
            var served=player.getInventory().items.stream().filter(item->BuiltInRegistries.ITEM.getKey(item.getItem()).equals(com.chi__you.foodinteractions.FestiveServings.portion())).findFirst().orElseThrow();
            check(stamp.equals(MealStamp.read(served))&&profile.cookingXp()==xp&&com.chi__you.foodinteractions.FestiveServings.remaining(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.above()).getBlock()))==3,"festive recipe: real craft-to-place-to-bowl chain keeps fixed chef quality and grants no duplicate preparation at serving");
        }finally{menu.setCarried(ItemStack.EMPTY);menu.removed(player);player.containerMenu=previous;player.getInventory().clearContent();com.chi__you.cuisinejournal.tracking.PlacedMealProduction.remove(level,pos.above());level.removeBlock(pos.above(),false);level.removeBlock(pos,false);level.removeBlock(pos.below(),false);}
    }
    private void festiveClick(ServerLevel level,ServerPlayer player,BlockPos pos,InteractionHand hand){
        var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player,hand,pos,hit));
    }
    private net.minecraft.nbt.CompoundTag festiveLedger(ServerLevel level){
        var data=level.getDataStorage().get(new net.minecraft.world.level.saveddata.SavedData.Factory<>(com.chi__you.cuisinejournal.tracking.PlacedMealProduction::new,(tag,registries)->{throw new AssertionError("Unexpected missing in-memory placed ledger");}),"cuisinejournal_placed_meals");
        return data==null?new net.minecraft.nbt.CompoundTag():data.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess());
    }
    private void reloadFestiveLedger(ServerLevel level)throws Exception {
        var saved=festiveLedger(level);var method=com.chi__you.cuisinejournal.tracking.PlacedMealProduction.class.getDeclaredMethod("load",net.minecraft.nbt.CompoundTag.class);method.setAccessible(true);
        var restored=(com.chi__you.cuisinejournal.tracking.PlacedMealProduction)method.invoke(null,saved);level.getDataStorage().set("cuisinejournal_placed_meals",restored);
        check(restored.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()).equals(saved),"festive chicken: actual SavedData codec roundtrip preserves stage/remaining portions/original stamp; not a whole-server restart");
    }
    private void barbequesGrill(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"barbequesdelight:grill",78);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"BBQ supplier"));
        var rawBeef=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("barbequesdelight:raw_beef_skewer")));
        var rawChicken=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("barbequesdelight:raw_chicken_skewer")));
        var beefRecipe=recipe(level,"barbequesdelight:recipes/grilling/grilled_beef_skewer");var chickenRecipe=recipe(level,"barbequesdelight:recipes/grilling/grilled_chicken_skewer");
        var camp=(net.minecraft.world.level.block.state.properties.BooleanProperty)be.getBlockState().getBlock().getStateDefinition().getProperty("has_campfire");
        try{
            check(rawBeef.getItem()!=net.minecraft.world.item.Items.AIR&&rawChicken.getItem()!=net.minecraft.world.item.Items.AIR&&com.chi__you.cuisinejournal.recipe.FluidRecipeBridge.inputs(beefRecipe).getFirst().test(rawBeef),"barbeques grill: actual shipped skewer recipe and singular ingredient are visible without a synthetic fixture");
            player.getInventory().clearContent();supplier.getInventory().clearContent();level.setBlock(pos,be.getBlockState().setValue(camp,false),3);
            var raw=rawBeef.copy();new MealStamp(3,true,5,supplier.getUUID(),"Raw skewer author").write(raw);raw.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Unfinished native skewer"));
            barbequesInsert(level,player,be,0,raw);Object[] entries=(Object[])field(be,"entries");set(entries[0],"time",10);var beforeRaw=profile.save();
            call(be,"tick");check(((Number)field(entries[0],"time")).intValue()==8,"barbeques grill: unheated native skewer cools by2 without speed or food transformation");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            check(level.getBlockState(pos).useWithoutItem(level,player,barbequesHit(level,be,0)).consumesAction()&&ItemStack.isSameItemSameComponents(player.getMainHandItem(),raw)&&profile.save().equals(beforeRaw),"barbeques grill: actual empty-hand withdrawal returns exact raw foreign quality/name and no internal owner tag or cooking reward");
            IngredientProvenance.sources(rawBeef,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));rawBeef.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Native named grilling input"));barbequesInsert(level,player,be,0,rawBeef);barbequesInsert(level,supplier,be,1,rawChicken);
            entries=(Object[])field(be,"entries");int firstDuration=((Number)field(entries[0],"duration")).intValue(),secondDuration=((Number)field(entries[1],"duration")).intValue();
            check(firstDuration==((Number)call(beefRecipe,"getBarbecuingTime")).intValue()&&secondDuration==((Number)call(chickenRecipe,"getBarbecuingTime")).intValue(),"barbeques grill: native entries retain independent shipped recipe durations");
            level.setBlock(pos,be.getBlockState().setValue(camp,true),3);call(be,"tick");
            check(((Number)field(entries[0],"time")).intValue()==1&&((Number)field(entries[1],"time")).intValue()==1,"barbeques grill: manual flip/burn device remains native+1 despite active speed provider");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);player.setShiftKeyDown(true);
            set(entries[0],"time",firstDuration/2-1);check(!level.getBlockState(pos).useWithoutItem(level,player,barbequesHit(level,be,0)).consumesAction()&&!Boolean.TRUE.equals(field(entries[0],"flipped")),"barbeques grill: actual native flip remains rejected before halfway");
            set(entries[0],"time",firstDuration/2);check(level.getBlockState(pos).useWithoutItem(level,player,barbequesHit(level,be,0)).consumesAction()&&Boolean.TRUE.equals(field(entries[0],"flipped")),"barbeques grill: actual native flip succeeds exactly at halfway");
            set(entries[1],"time",secondDuration/2+5);check(level.getBlockState(pos).useWithoutItem(level,player,barbequesHit(level,be,1)).consumesAction()&&((Number)field(entries[1],"time")).intValue()==secondDuration/2,"barbeques grill: late native flip resets only its own timer to halfway");
            check(!level.getBlockState(pos).useWithoutItem(level,player,barbequesHit(level,be,0)).consumesAction(),"barbeques grill: already flipped native serving cannot be flipped twice");player.setShiftKeyDown(false);
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());check(restored!=null,"barbeques grill: real host serializer reloads the partially flipped two-slot device");level.setBlockEntity(restored);be=restored;entries=(Object[])field(be,"entries");
            check(Boolean.TRUE.equals(field(entries[0],"flipped"))&&((Number)field(entries[0],"time")).intValue()==firstDuration/2&&((Number)field(entries[1],"duration")).intValue()==secondDuration,"barbeques grill: native independent flip/timer/duration state survives BE save/load");
            var expected=(ItemStack)call(beefRecipe,"assemble",new net.minecraft.world.item.crafting.SingleRecipeInput((ItemStack)call(be,"getStack",0)),level.registryAccess());expected.applyComponents(((ItemStack)call(be,"getStack",0)).getComponentsPatch());
            set(entries[0],"time",firstDuration-1);set(entries[1],"time",secondDuration-1);var beforeCooking=profile.save();call(be,"tick");
            var cooked=(ItemStack)call(be,"getStack",0);var chicken=(ItemStack)call(be,"getStack",1);
            check(cooked.is(beefRecipe.getResultItem(level.registryAccess()).getItem())&&chicken.is(chickenRecipe.getResultItem(level.registryAccess()).getItem())&&profile.save().equals(beforeCooking),"barbeques grill: actual flipped native completion creates two products but awards no unclaimed XP");
            check(com.chi__you.cuisinejournal.food.FoodVariantIdentity.sameProduct(cooked,expected,new java.util.HashSet<>(java.util.stream.Stream.concat(com.chi__you.cuisinejournal.food.FoodVariantIdentity.PRODUCTION_BOOKKEEPING.stream(),java.util.stream.Stream.of("cuisinejournal:manual_grill_owner")).toList())),"barbeques grill: native component patch transformation including original name is preserved without changing product nutrition");
            var beefBatch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(cooked).getCompound(ProductionTracker.PENDING));var chickenBatch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(chicken).getCompound(ProductionTracker.PENDING));
            check(beefBatch.contributors().equals(java.util.Set.of(player.getUUID()))&&chickenBatch.contributors().equals(java.util.Set.of(supplier.getUUID()))&&IngredientProvenance.sources(cooked).contains("minecraft:apple"),"barbeques grill: after native reload each product keeps its actual input supplier and upstream ingredient history");
            var cookedBefore=cooked.copy();var chickenBefore=chicken.copy();saved=be.saveWithFullMetadata(level.registryAccess());restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());check(restored!=null,"barbeques grill: actual finished two-slot device reloads before collection");level.setBlockEntity(restored);be=restored;
            check(ItemStack.isSameItemSameComponents(cookedBefore,(ItemStack)call(be,"getStack",0))&&ItemStack.isSameItemSameComponents(chickenBefore,(ItemStack)call(be,"getStack",1)),"barbeques grill: completed native products preserve exact components and separate pending batches across host serialization");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);check(level.getBlockState(pos).useWithoutItem(level,player,barbequesHit(level,be,0)).consumesAction(),"barbeques grill: actual empty-hand collection delivers cooked result");quality(player,player.getMainHandItem(),"barbeques native hand");var afterBeef=profile.save();
            check(((ItemStack)call(be,"getStack",0)).isEmpty()&&!afterBeef.equals(beforeCooking)&&!com.chi__you.cuisinejournal.data.StackData.read(player.getMainHandItem()).contains(ProductionTracker.PENDING),"barbeques grill: accepted hand result settles one batch and removes replayable pending credit");
            supplier.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.STICK));check(level.getBlockState(pos).useWithoutItem(level,supplier,barbequesHit(level,be,1)).consumesAction(),"barbeques grill: actual occupied-hand collection follows native inventory delivery");
            var accepted=supplier.getInventory().items.stream().filter(item->item.is(chickenRecipe.getResultItem(level.registryAccess()).getItem())).findFirst().orElseThrow();quality(supplier,accepted,"barbeques native inventory");
            check(profile.save().equals(afterBeef)&&((ItemStack)call(be,"getStack",1)).isEmpty(),"barbeques grill: supplier inventory claim does not credit the nearby other cook");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);level.getBlockState(pos).useWithoutItem(level,player,barbequesHit(level,be,0));check(profile.save().equals(afterBeef),"barbeques grill: repeated empty extraction has no cooking reward");
            barbequesInsert(level,player,be,0,rawBeef);entries=(Object[])field(be,"entries");set(entries[0],"time",firstDuration-1);var beforeBurn=profile.save();call(be,"tick");
            check(((ItemStack)call(be,"getStack",0)).is(rawBeef.getItem())&&!com.chi__you.cuisinejournal.data.StackData.read((ItemStack)call(be,"getStack",0)).contains(ProductionTracker.PENDING),"barbeques grill: missed flip reaches native deadline without inventing a cooked output");
            set(entries[0],"time",firstDuration*2-1);call(be,"tick");var burnt=(ItemStack)call(be,"getStack",0);
            check(Boolean.TRUE.equals(field(entries[0],"burnt"))&&BuiltInRegistries.ITEM.getKey(burnt.getItem()).toString().equals("barbequesdelight:burnt_skewer")&&(!com.chi__you.cuisinejournal.data.StackData.has(burnt)||!com.chi__you.cuisinejournal.data.StackData.read(burnt).contains(ProductionTracker.PENDING))&&profile.save().equals(beforeBurn),"barbeques grill: original double-duration burn window destroys missed-flip food without fabricating a cooking batch; item="+burnt.save(level.registryAccess())+"; burnt="+field(entries[0],"burnt")+"; unchanged="+profile.save().equals(beforeBurn));
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);level.getBlockState(pos).useWithoutItem(level,player,barbequesHit(level,be,0));check(profile.save().equals(beforeBurn),"barbeques grill: taking burnt food grants no cooking reward");
            barbequesPolicy(level,player,be,rawBeef);
            barbequesOverflow(level,player,be,rawChicken);
        }finally{player.setShiftKeyDown(false);supplier.setShiftKeyDown(false);player.getInventory().clearContent();supplier.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos,false);}
    }
    private net.minecraft.world.phys.BlockHitResult barbequesHit(ServerLevel level,BlockEntity be,int slot)throws Exception {
        var pos=be.getBlockPos();var nativeHit=be.getClass().getMethod("getSlotForHitting",net.minecraft.world.phys.BlockHitResult.class,net.minecraft.world.level.Level.class);
        for(double x:new double[]{.25,.75})for(double z:new double[]{.25,.75}){var hit=new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(pos.getX()+x,pos.getY()+.92,pos.getZ()+z),net.minecraft.core.Direction.UP,pos,false);if(((Number)nativeHit.invoke(be,hit,level)).intValue()==slot)return hit;}
        throw new AssertionError("Native barbeques slot could not be hit: "+slot);
    }
    private void barbequesInsert(ServerLevel level,ServerPlayer player,BlockEntity be,int slot,ItemStack input)throws Exception {
        player.setShiftKeyDown(false);player.setItemInHand(InteractionHand.MAIN_HAND,input.copy());
        check(level.getBlockState(be.getBlockPos()).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,barbequesHit(level,be,slot)).consumesAction()&&player.getMainHandItem().isEmpty(),"barbeques grill: native item-phase inserts exactly one physical skewer in slot"+slot);
    }
    private void barbequesComplete(ServerLevel level,BlockEntity be,int slot)throws Exception {
        var entry=((Object[])field(be,"entries"))[slot];int duration=((Number)field(entry,"duration")).intValue();set(entry,"time",duration/2);
        check(Boolean.TRUE.equals(call(be,"flip",slot)),"barbeques grill: policy fixture still requires native successful flip");set(entry,"time",duration-1);call(be,"tick");
    }
    private void barbequesPolicy(ServerLevel level,ServerPlayer player,BlockEntity be,ItemStack input)throws Exception {
        var rollback=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();var current=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");current.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        try{
            check(original!=null&&!original.capabilities().contains(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING),"barbeques grill: declaration never promises speed for native flip/burn windows");
            for(String disabled:List.of("station","item_input","item_output","right_click_take","recipe_type","adapter")){
                rollback.run();var caps=new java.util.HashSet<>(original.capabilities());if(List.of("item_input","item_output","right_click_take").contains(disabled))caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.valueOf(disabled.toUpperCase(java.util.Locale.ROOT)));
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,!disabled.equals("station"),disabled.equals("adapter")?com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Adapter.COOKING_POT:original.adapter(),original.method(),caps,disabled.equals("recipe_type")?java.util.Set.of(ResourceLocation.withDefaultNamespace("smelting")):original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                player.getInventory().clearContent();barbequesInsert(level,player,be,0,input);var before=profile.save();barbequesComplete(level,be,0);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                check(level.getBlockState(be.getBlockPos()).useWithoutItem(level,player,barbequesHit(level,be,0)).consumesAction(),"barbeques grill: disabled "+disabled+" still allows native physical skewer collection");var result=player.getMainHandItem();
                check(!result.isEmpty()&&!result.is(input.getItem())&&(MealStamp.read(result)==null||MealStamp.read(result).cookId()==null)&&(!com.chi__you.cuisinejournal.data.StackData.has(result)||!com.chi__you.cuisinejournal.data.StackData.read(result).contains(ProductionTracker.PENDING)&&!com.chi__you.cuisinejournal.data.StackData.read(result).contains("cuisinejournal:manual_grill_owner"))&&profile.save().equals(before),"barbeques grill: disabled "+disabled+" cannot grant authored quality/progression or leave replayable input/pending credit");
            }
            rollback.run();player.getInventory().clearContent();barbequesInsert(level,player,be,0,input);var before=profile.save();barbequesComplete(level,be,0);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);level.getBlockState(be.getBlockPos()).useWithoutItem(level,player,barbequesHit(level,be,0));
            check(MealStamp.read(player.getMainHandItem())!=null&&player.getUUID().equals(MealStamp.read(player.getMainHandItem()).cookId())&&!profile.save().equals(before),"barbeques grill: restored live definition resumes real output authorship and accepted reward");
            barbequesInsert(level,player,be,0,input);barbequesComplete(level,be,0);before=profile.save();var caps=new java.util.HashSet<>(original.capabilities());caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.RIGHT_CLICK_TAKE);
            var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,true,original.adapter(),original.method(),caps,original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);level.getBlockState(be.getBlockPos()).useWithoutItem(level,player,barbequesHit(level,be,0));
            var denied=player.getMainHandItem();check(!denied.isEmpty()&&!com.chi__you.cuisinejournal.data.StackData.read(denied).contains(ProductionTracker.PENDING)&&profile.save().equals(before),"barbeques grill: disabling collection after real completion clears old pending credit without consuming the native product");
        }finally{rollback.run();}
    }
    private void barbequesOverflow(ServerLevel level,ServerPlayer player,BlockEntity be,ItemStack input)throws Exception {
        player.getInventory().clearContent();barbequesInsert(level,player,be,0,input);barbequesComplete(level,be,0);
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var before=profile.save();for(int slot=0;slot<36;slot++)player.getInventory().setItem(slot,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));
        ejected.clear();capturingEjection=true;try{check(level.getBlockState(be.getBlockPos()).useWithoutItem(level,player,barbequesHit(level,be,0)).consumesAction(),"barbeques grill: occupied-hand/full-inventory collection preserves the native overflow path");}finally{capturingEjection=false;}
        var drops=ejected.stream().filter(entity->!entity.getItem().is(net.minecraft.world.item.Items.COBBLESTONE)).toList();
        check(drops.size()==1&&drops.getFirst().getItem().getCount()==1&&((ItemStack)call(be,"getStack",0)).isEmpty()&&profile.save().equals(before)&&com.chi__you.cuisinejournal.data.StackData.read(drops.getFirst().getItem()).contains(ProductionTracker.PENDING),"barbeques grill: full native inventory drops exactly one pending physical product without unaccepted cooking XP");
        var item=drops.getFirst();var stamp=MealStamp.read(item.getItem());player.getInventory().clearContent();item.setNoPickUpDelay();item.playerTouch(player);
        var result=player.getInventory().items.stream().filter(value->!value.isEmpty()).findFirst().orElseThrow();quality(player,result,"barbeques overflow pickup");
        check(!profile.save().equals(before)&&(stamp==null||stamp.equals(MealStamp.read(result))),"barbeques grill: later real overflow pickup settles once without rerolling any fixed product quality");
        var after=profile.save();item.playerTouch(player);check(profile.save().equals(after),"barbeques grill: repeated removed overflow entity pickup grants no duplicate reward");
    }
    private void bountifulPlacedFoods(ServerLevel level,ServerPlayer player)throws Exception {
        var pos=new BlockPos(164,180,8);var previous=player.position();player.setPos(pos.getCenter());
        String mode=com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.get();
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        try{
            var quarters=BuiltInRegistries.BLOCK.stream().filter(com.chi__you.cuisinejournal.food.BountifulFaresFoods::quarter).toList();
            check(!quarters.isEmpty(),"bountiful placed: actual registered quarter-pastry family is recognized in its current host package");
            for(var block:quarters){
                level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
                var original=new ItemStack(block.asItem());if(original.isEmpty())original=new ItemStack(net.minecraft.world.item.Items.PUMPKIN_PIE);var stamp=new MealStamp(3,true,5,player.getUUID(),"Pastry cook");stamp.write(original);
                var base=com.chi__you.cuisinejournal.food.BountifulFaresFoods.serving(block).getFoodProperties(player);
                check(base!=null&&base.nutrition()==4&&Math.abs(com.chi__you.cuisinejournal.food.FoodPropertiesAccess.modifier(base)-.3F)<.0001,"bountiful placed: actual quarter pastry keeps native per-bite4/.3 food properties "+BuiltInRegistries.BLOCK.getKey(block));
                for(String selected:List.of("vanilla","valheim")){
                    com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set(selected);var state=block.defaultBlockState();level.setBlock(pos,state,3);com.chi__you.cuisinejournal.food.PlacedFoodConsumption.placed(level,pos,state,original);
                    player.getInventory().clearContent();player.setShiftKeyDown(false);player.getFoodData().setFoodLevel(0);player.getFoodData().setSaturation(0);var active=com.chi__you.cuisinejournal.food.CuisineFoodService.state(player);active.clear();
                    var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);
                    check(state.useWithoutItem(level,player,hit).consumesAction()&&com.chi__you.cuisinejournal.food.DelightPlacedFoods.value(level.getBlockState(pos),"bites")==1,"bountiful placed: native quarter-pastry bite consumes one of four physical portions in "+selected);
                    if(selected.equals("vanilla")){
                        var config=com.chi__you.cuisinejournal.config.ConfigManager.server().mastery.bonuses;var expected=com.chi__you.cuisinejournal.food.CuisineVanillaBonuses.calculate(4,.3F,stamp,config.vanillaSaturationMultiplierPerStar,config.vanillaMaxStarSaturation,config.vanillaPerfectNutritionMultiplier);
                        check(player.getFoodData().getFoodLevel()==expected.nutrition()&&Math.abs(player.getFoodData().getSaturationLevel()-Math.min(expected.nutrition(),expected.nutrition()*expected.saturationModifier()*2))<.0001,"bountiful placed: native int/float pastry bite applies perfect/star nutrition exactly once");
                        for(int bite=1;bite<4;bite++){player.getFoodData().setFoodLevel(0);check(level.getBlockState(pos).useWithoutItem(level,player,hit).consumesAction(),"bountiful placed: remaining native pastry bite is consumable "+bite);}check(level.getBlockState(pos).isAir(),"bountiful placed: fourth native bite removes pastry with no extra serving");
                    }else{
                        check(player.getFoodData().getFoodLevel()==0&&active.allFoods().size()==1&&stamp.equals(MealStamp.read(active.allFoods().getFirst().stack())),"bountiful placed: Valheim bite suppresses native hunger and preserves pastry quality/cook in one food slot");
                        var before=level.getBlockState(pos);check(!before.useWithoutItem(level,player,hit).consumesAction()&&level.getBlockState(pos).equals(before),"bountiful placed: rejected Valheim pastry repeat cannot spend a second physical portion");
                    }
                    active.clear();level.removeBlock(pos,false);
                }
            }
            var dish=BuiltInRegistries.BLOCK.stream().filter(com.chi__you.cuisinejournal.food.BountifulFaresFoods::table).findFirst().orElseThrow();
            for(String selected:List.of("vanilla","valheim")){
                com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set(selected);level.setBlock(pos,dish.defaultBlockState(),3);var state=level.getBlockState(pos);
                var food=new ItemStack(net.minecraft.world.item.Items.COOKIE);new MealStamp(4,true,5,java.util.UUID.randomUUID(),"Original ceramic dish cook").write(food);food.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Stored ceramic serving"));
                player.setShiftKeyDown(false);player.setItemInHand(InteractionHand.MAIN_HAND,food.copy());var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);var beforeStore=profile.save();
                check(state.useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction()&&player.getMainHandItem().isEmpty(),"bountiful ceramic: actual native item-phase stores one complete cookie in "+selected);
                var be=level.getBlockEntity(pos);check(ItemStack.isSameItemSameComponents(((net.minecraft.world.Container)be).getItem(0),food)&&profile.save().equals(beforeStore),"bountiful ceramic: decorative storage preserves full foreign quality/name without new cooking credit");
                var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,state,saved,level.registryAccess());check(restored!=null,"bountiful ceramic: real native BE save/load retains stored serving");level.setBlockEntity(restored);
                player.setShiftKeyDown(true);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                check(state.useItemOn(ItemStack.EMPTY,level,player,InteractionHand.MAIN_HAND,hit).consumesAction()&&ItemStack.isSameItemSameComponents(player.getMainHandItem(),food)&&profile.save().equals(beforeStore),"bountiful ceramic: actual native sneak withdrawal returns exact stored serving with no quality reroll or cooking credit");
                player.setShiftKeyDown(false);check(state.useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"bountiful ceramic: withdrawn serving can be stored again natively");
                player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);player.getFoodData().setFoodLevel(0);player.getFoodData().setSaturation(0);var active=com.chi__you.cuisinejournal.food.CuisineFoodService.state(player);active.clear();
                check(state.useItemOn(ItemStack.EMPTY,level,player,InteractionHand.MAIN_HAND,hit).consumesAction()&&((net.minecraft.world.Container)restored).getItem(0).isEmpty(),"bountiful ceramic: actual native dish consumption removes exactly the stored physical serving");
                if(selected.equals("valheim"))check(player.getFoodData().getFoodLevel()==0&&active.allFoods().size()==1&&MealStamp.read(food).equals(MealStamp.read(active.allFoods().getFirst().stack())),"bountiful ceramic: Valheim eating stores original foreign author/quality and suppresses hunger");
                else{var base=food.getItem().getFoodProperties(food,player);var config=com.chi__you.cuisinejournal.config.ConfigManager.server().mastery.bonuses;var expected=com.chi__you.cuisinejournal.food.CuisineVanillaBonuses.calculate(base.nutrition(),com.chi__you.cuisinejournal.food.FoodPropertiesAccess.modifier(base),MealStamp.read(food),config.vanillaSaturationMultiplierPerStar,config.vanillaMaxStarSaturation,config.vanillaPerfectNutritionMultiplier);check(player.getFoodData().getFoodLevel()==expected.nutrition()&&Math.abs(player.getFoodData().getSaturationLevel()-Math.min(expected.nutrition(),expected.nutrition()*expected.saturationModifier()*2))<.0001,"bountiful ceramic: Vanilla item finishUsingItem applies original perfect nutrition/saturation exactly once; actual="+player.getFoodData().getFoodLevel()+"/"+player.getFoodData().getSaturationLevel()+"; expected="+expected);}
                active.clear();level.removeBlock(pos,false);
            }
        }finally{com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set(mode);com.chi__you.cuisinejournal.food.CuisineFoodService.state(player).clear();player.setShiftKeyDown(false);player.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos,false);level.removeBlock(pos.below(),false);}
    }
    private void bountifulGristmill(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"bountifulfares:gristmill",75);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var before=profile.save();
        var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Milling supplier"));
        try{
            var type=ResourceLocation.parse("bountifulfares:milling_recipe");int recipes=0;
            for(var holder:level.getRecipeManager().getRecipes())if(type.equals(BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()))){
                var inputs=com.chi__you.cuisinejournal.recipe.FluidRecipeBridge.inputs(holder.value());
                check(inputs.size()==1&&!inputs.getFirst().isEmpty(),"bountiful mill: shipped recipe retains exactly one actual native ingredient "+holder.id());recipes++;
            }
            check(recipes>0,"bountiful mill: actual installed native milling recipes load without synthetic fixtures");
            var recipe=recipe(level,"bountifulfares:flour_from_wheat_milling");var result=recipe.getResultItem(level.registryAccess());
            check(!result.has(net.minecraft.core.component.DataComponents.FOOD)&&!CulinaryRegistries.current().isTracked(BuiltInRegistries.ITEM.getKey(result.getItem())),"bountiful mill: shipped flour is a real nonfood ingredient, not fabricated cuisine");
            var inventory=(net.minecraft.world.Container)be;player.getInventory().clearContent();
            var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",90,player.getInventory(),player);player.containerMenu=menu;
            var wheat=new ItemStack(net.minecraft.world.item.Items.WHEAT,2);IngredientProvenance.sources(wheat,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));
            try{menu.setCarried(wheat);menu.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,player);check(menu.getCarried().isEmpty()&&inventory.getItem(0).getCount()==2,"bountiful mill: actual native menu accepts two physical wheat inputs");}
            finally{menu.setCarried(ItemStack.EMPTY);menu.removed(player);player.containerMenu=player.inventoryMenu;}
            inventory.setItem(1,new ItemStack(net.minecraft.world.item.Items.STONE,64));set(be,"progress",10);
            com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.of(type),null);call(be,"tick",level,pos,be.getBlockState(),be);
            check(((Number)field(be,"progress")).intValue()==8&&inventory.getItem(0).getCount()==2,"bountiful mill: blocked native output decays progress by2 without extra speed or consumption");
            inventory.setItem(1,ItemStack.EMPTY);call(be,"tick",level,pos,be.getBlockState(),be);
            check(((Number)field(be,"progress")).intValue()==10,"bountiful mill: valid native recipe passive progress advances exactly2 with speed request");
            var beforeLedger=ledger(be).save();var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());check(restored!=null,"bountiful mill: native device serializes mid-progress");level.setBlockEntity(restored);be=restored;inventory=(net.minecraft.world.Container)be;
            check(((Number)field(be,"progress")).intValue()==10&&ledger(be).save().equals(beforeLedger),"bountiful mill: native progress and exact input ledger survive real registry-aware BE load");
            int total=((Number)field(be,"maxProgress")).intValue();set(be,"progress",total-1);
            com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.of(type),null);call(be,"tick",level,pos,be.getBlockState(),be);
            check(inventory.getItem(0).getCount()==1&&inventory.getItem(1).getCount()==result.getCount()&&((Number)field(be,"progress")).intValue()==0,"bountiful mill: bounded native completion consumes one wheat and produces exact shipped flour count");
            var batch=ledger(be).peek(1);check(batch!=null&&batch.count()==result.getCount()&&batch.belongsTo(player.getUUID())&&IngredientProvenance.sources(inventory.getItem(1)).contains("minecraft:apple"),"bountiful mill: true input contributor and upstream source survive native BE reload and transformation");
            var nativeInventory=inventory;operation(supplier,be,()->{var other=new ItemStack(net.minecraft.world.item.Items.WHEAT);IngredientProvenance.sources(other,List.of(new ItemStack(net.minecraft.world.item.Items.CARROT)));nativeInventory.setItem(0,other);});
            set(be,"progress",total-1);com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.of(type),null);call(be,"tick",level,pos,be.getBlockState(),be);
            var combined=ledger(be).peek(1);var sources=IngredientProvenance.sources(inventory.getItem(1));
            check(inventory.getItem(1).getCount()==2*result.getCount()&&combined!=null&&combined.count()==2*result.getCount()&&combined.contributors().equals(java.util.Set.of(player.getUUID(),supplier.getUUID()))&&sources.contains("minecraft:apple")&&sources.contains("minecraft:carrot"),"bountiful mill: repeated native output replacement retains exact portions and both input histories; actual="+combined+"; sources="+sources);
            menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",91,player.getInventory(),player);player.containerMenu=menu;
            try{menu.clicked(1,0,net.minecraft.world.inventory.ClickType.PICKUP,player);var taken=menu.getCarried();check(taken.getCount()==2*result.getCount()&&inventory.getItem(1).isEmpty()&&(MealStamp.read(taken)==null||MealStamp.read(taken).cookId()==null)&&profile.save().equals(before),"bountiful mill: actual native flour extraction gives exact physical amount without cooking XP or fabricated authored food quality");}
            finally{menu.setCarried(ItemStack.EMPTY);menu.removed(player);player.containerMenu=player.inventoryMenu;}
            call(be,"tick",level,pos,be.getBlockState(),be);check(ledger(be).peek(1)==null&&profile.save().equals(before),"bountiful mill: next native reconciliation clears the untracked ingredient ledger without awarding a delayed cooking reward");
            var currentInventory=inventory;operation(player,be,()->currentInventory.setItem(0,new ItemStack(net.minecraft.world.item.Items.WHEAT)));
            com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.of(type),null);
            bountifulWaitPolicy(level,be);
        }finally{player.containerMenu=player.inventoryMenu;player.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos,false);}
    }
    private void bountifulWaitPolicy(ServerLevel level,BlockEntity be)throws Exception {
        var rollback=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();var current=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");current.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);
        try{
            for(String disabled:List.of("timed_processing","station","adapter","recipe_type")){
                rollback.run();var caps=new java.util.HashSet<>(original.capabilities());if(disabled.equals("timed_processing"))caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING);
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,!disabled.equals("station"),disabled.equals("adapter")?com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Adapter.CAMPFIRE:original.adapter(),original.method(),caps,disabled.equals("recipe_type")?java.util.Set.of(ResourceLocation.withDefaultNamespace("smelting")):original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                int before=((Number)field(be,"progress")).intValue();call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);check(((Number)field(be,"progress")).intValue()==before+1,"bountiful mill: disabling "+disabled+" preserves native+1 despite an existing same-tick speed request");
            }
            rollback.run();int before=((Number)field(be,"progress")).intValue();call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);check(((Number)field(be,"progress")).intValue()==before+2,"bountiful mill: restoring definition resumes passive+2 on the same live device");
        }finally{rollback.run();}
    }
    private void blockheadsOven(ServerLevel level,ServerPlayer player,String name,int offset)throws Exception {
        var be=station(level,"cookingforblockheads:"+name,offset);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Oven supplier"));
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        try {
            for(var color:net.minecraft.world.item.DyeColor.values()){
                var id=ResourceLocation.parse("cookingforblockheads:"+color.getSerializedName()+"_oven");var rule=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);
                check(BuiltInRegistries.BLOCK.containsKey(id)&&rule!=null&&!rule.capabilities().contains(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING),"blockheads oven: actual dyed host station is declared without speed "+color);
            }
            player.getInventory().clearContent();supplier.getInventory().clearContent();
            var beef=new ItemStack(net.minecraft.world.item.Items.BEEF);IngredientProvenance.sources(beef,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));
            blockheadsInsert(player,be,0,beef);blockheadsInsert(supplier,be,1,new ItemStack(net.minecraft.world.item.Items.CHICKEN));blockheadsInsert(player,be,3,new ItemStack(net.minecraft.world.item.Items.COAL,2));
            var inventory=(net.minecraft.world.Container)call(be,"getInternalContainer");var beforeCook=profile.save();
            call(be,"serverTick",level,pos,be.getBlockState());
            check(inventory.getItem(0).isEmpty()&&inventory.getItem(7).is(net.minecraft.world.item.Items.BEEF)&&profile.save().equals(beforeCook),"blockheads oven: first native raw relocation is not a finished recipe or reward");
            call(be,"serverTick",level,pos,be.getBlockState());
            check(((int[])field(be,"slotCookTime"))[0]==1&&inventory.getItem(8).is(net.minecraft.world.item.Items.CHICKEN)&&inventory.getItem(3).getCount()==1,"blockheads oven: native fuel starts once, passive timer remains+1, next raw input moves separately");
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"blockheads oven: native device reloads mid-processing");level.setBlockEntity(restored);be=restored;inventory=(net.minecraft.world.Container)call(be,"getInternalContainer");
            check(be.getPersistentData().getCompound("cuisinejournal:blockheads_inputs").equals(saved.getCompound("cuisinejournal:blockheads_inputs"))&&((int[])field(be,"slotCookTime"))[0]==1,"blockheads oven: journal-only input ledger and native timer survive the actual host save/load path");
            for(int slot=4;slot<=6;slot++)inventory.setItem(slot,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));
            Object config=callStatic("net.blay09.mods.cookingforblockheads.CookingForBlockheadsConfig","getActive");int duration=(int)Math.ceil(200*((Number)field(config,"ovenCookTimeMultiplier")).doubleValue());
            var timers=(int[])field(be,"slotCookTime");timers[0]=duration-1;timers[1]=duration-1;int fuel=((Number)field(be,"furnaceBurnTime")).intValue();
            call(be,"serverTick",level,pos,be.getBlockState());
            check(inventory.getItem(7).is(net.minecraft.world.item.Items.COOKED_BEEF)&&inventory.getItem(8).is(net.minecraft.world.item.Items.COOKED_CHICKEN)&&timers[0]==0&&timers[1]==-1,"blockheads oven: blocked output retains two native finished servings and the native failed-transfer setter resets only its own timer; actual="+inventory.getItem(7)+","+inventory.getItem(8)+"; timers="+java.util.Arrays.toString(timers));
            check(((Number)field(be,"furnaceBurnTime")).intValue()==fuel-1&&profile.save().equals(beforeCook),"blockheads oven: native fuel burns one tick, offline makers receive no premature progression");
            var pending=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(inventory.getItem(7)).getCompound(ProductionTracker.PENDING));
            check(pending.contributors().equals(java.util.Set.of(player.getUUID()))&&pending.ingredients().stream().anyMatch(value->value.startsWith("minecraft:beef|"))&&pending.ingredients().stream().noneMatch(value->value.startsWith("minecraft:coal|")),"blockheads oven: real raw input keeps its cook across transit and fuel never becomes an ingredient");
            check(IngredientProvenance.sources(inventory.getItem(7)).contains("minecraft:apple"),"blockheads oven: upstream raw ingredient flavor provenance survives native transformation");
            call(be,"serverTick",level,pos,be.getBlockState());
            check(inventory.getItem(7).getCount()==1&&inventory.getItem(8).getCount()==1&&profile.save().equals(beforeCook),"blockheads oven: repeated blocked ticks neither recreate products nor grant cooking rewards");
            var completed=be.saveWithFullMetadata(level.registryAccess());restored=BlockEntity.loadStatic(pos,be.getBlockState(),completed,level.registryAccess());check(restored!=null,"blockheads oven: finished pending outputs survive native device serialization");level.setBlockEntity(restored);be=restored;inventory=(net.minecraft.world.Container)call(be,"getInternalContainer");
            for(int slot=4;slot<=6;slot++)inventory.setItem(slot,ItemStack.EMPTY);
            // The native blocked-transfer setter resets its completion sentinel; preserve the retry wait/order.
            for(int tick=0;tick<=duration+1;tick++){
                boolean foundBeef=false,foundChicken=false;for(int slot=4;slot<=6;slot++){foundBeef|=inventory.getItem(slot).is(net.minecraft.world.item.Items.COOKED_BEEF);foundChicken|=inventory.getItem(slot).is(net.minecraft.world.item.Items.COOKED_CHICKEN);}
                if(foundBeef&&foundChicken)break;call(be,"serverTick",level,pos,be.getBlockState());
            }
            check(inventory.getItem(7).isEmpty()&&inventory.getItem(8).isEmpty(),"blockheads oven: native retry countdown and transfer order eventually release both blocked products without journal-forced movement");
            var first=blockheadsTake(player,be,false,net.minecraft.world.item.Items.COOKED_BEEF);quality(player,first,"blockheads oven "+name);var afterClaim=profile.save();
            check(first.is(net.minecraft.world.item.Items.COOKED_BEEF)&&!afterClaim.equals(beforeCook)&&!com.chi__you.cuisinejournal.data.StackData.read(first).contains(ProductionTracker.PENDING),"blockheads oven: actual native menu pickup claims exactly the first cook's completed serving");
            call(be,"serverTick",level,pos,be.getBlockState());var second=blockheadsTake(supplier,be,true,net.minecraft.world.item.Items.COOKED_CHICKEN);quality(supplier,second,"blockheads oven supplier "+name);
            check(second.is(net.minecraft.world.item.Items.COOKED_CHICKEN)&&profile.save().equals(afterClaim),"blockheads oven: native shift-click accepts the other supplier's serving without cross-credit");
            blockheadsTake(player,be,false,net.minecraft.world.item.Items.COOKED_BEEF);check(profile.save().equals(afterClaim),"blockheads oven: empty menu extraction cannot grant a repeated reward");
        }finally{player.containerMenu=player.inventoryMenu;supplier.containerMenu=supplier.inventoryMenu;player.getInventory().clearContent();supplier.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos,false);}
    }
    private void blockheadsInsert(ServerPlayer player,BlockEntity be,int slot,ItemStack input)throws Exception {
        var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",84,player.getInventory(),player);player.containerMenu=menu;
        try{menu.setCarried(input.copy());menu.clicked(slot,0,net.minecraft.world.inventory.ClickType.PICKUP,player);check(menu.getCarried().isEmpty(),"blockheads oven: real native menu insertion consumes the physical cursor stack in slot"+slot);}
        finally{menu.removed(player);player.containerMenu=player.inventoryMenu;}
    }
    private ItemStack blockheadsTake(ServerPlayer player,BlockEntity be,boolean shift,net.minecraft.world.item.Item expected)throws Exception {
        var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",85,player.getInventory(),player);player.containerMenu=menu;
        try{
            player.getInventory().clearContent();int output=4;for(int slot=4;slot<=6;slot++)if(menu.getSlot(slot).getItem().is(expected)){output=slot;break;}menu.clicked(output,0,shift?net.minecraft.world.inventory.ClickType.QUICK_MOVE:net.minecraft.world.inventory.ClickType.PICKUP,player);
            return shift?player.getInventory().items.stream().filter(item->!item.isEmpty()).findFirst().orElse(ItemStack.EMPTY).copy():menu.getCarried().copy();
        }finally{menu.setCarried(ItemStack.EMPTY);menu.removed(player);player.containerMenu=player.inventoryMenu;}
    }
    private void blockheadsToaster(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"cookingforblockheads:toaster",69);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Toast supplier"));var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        var originals=List.copyOf(level.getRecipeManager().getRecipes());
        var fixture=(Recipe<?>)Class.forName("net.blay09.mods.cookingforblockheads.recipe.ToasterRecipe").getConstructor(net.minecraft.world.item.crafting.Ingredient.class,ItemStack.class).newInstance(net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.world.item.Items.PORKCHOP),new ItemStack(net.minecraft.world.item.Items.COOKED_PORKCHOP));
        var recipes=new ArrayList<net.minecraft.world.item.crafting.RecipeHolder<?>>(originals);recipes.add(new net.minecraft.world.item.crafting.RecipeHolder<>(ResourceLocation.parse("cuisinejournal:port_smoke_toaster"),fixture));
        try{
            level.getRecipeManager().replaceRecipes(recipes);check(true,"blockheads toaster: explicit native custom-recipe fixture tests transformed-item settlement; shipped bread fallback is tested separately");
            player.getInventory().clearContent();supplier.getInventory().clearContent();var bread=new ItemStack(net.minecraft.world.item.Items.BREAD);new MealStamp(3,true,5,supplier.getUUID(),"Original bread cook").write(bread);
            var nativeBread=(ItemStack)call(be,"toastItem",bread.copy());var before=profile.save();blockheadsToastInsert(level,player,be,bread);blockheadsToastInsert(level,supplier,be,new ItemStack(net.minecraft.world.item.Items.PORKCHOP));
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.STICK));var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);
            check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction()&&Boolean.TRUE.equals(call(be,"isActive"))&&player.getMainHandItem().is(net.minecraft.world.item.Items.STICK),"blockheads toaster: actual native full-device held-item interaction starts without consuming the held item");
            com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.of("cookingforblockheads","toaster"),null);call(be,"serverTick",level,pos,be.getBlockState());
            check(((Number)field(be,"toastTicks")).intValue()==1198,"blockheads toaster: native1200tick passive countdown receives exactly one speed bonus");
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());check(restored!=null,"blockheads toaster: active native device saves and restores");level.setBlockEntity(restored);be=restored;
            check(((Number)field(be,"toastTicks")).intValue()==1198&&be.getPersistentData().getCompound("cuisinejournal:blockheads_inputs").equals(saved.getCompound("cuisinejournal:blockheads_inputs")),"blockheads toaster: active timer and journal-only contributor ledger survive host serialization");
            com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,pos,com.chi__you.cuisinejournal.recipe.CookingMethod.of("cookingforblockheads","toaster"),null);blockheadsToasterWaitPolicy(level,be);set(be,"toastTicks",1);ejected.clear();capturingEjection=true;
            try{call(be,"serverTick",level,pos,be.getBlockState());}finally{capturingEjection=false;}
            check(ejected.size()==2&&!Boolean.TRUE.equals(call(be,"isActive"))&&((net.minecraft.world.Container)call(be,"getContainer")).isEmpty(),"blockheads toaster: native completion emits exactly two physical servings, clears inputs and stops");
            var baked=ejected.stream().filter(entity->entity.getItem().is(net.minecraft.world.item.Items.BREAD)).findFirst().orElseThrow();var pork=ejected.stream().filter(entity->entity.getItem().is(net.minecraft.world.item.Items.COOKED_PORKCHOP)).findFirst().orElseThrow();
            check(ItemStack.isSameItemSameComponents(baked.getItem(),nativeBread)&&profile.save().equals(before),"blockheads toaster: native same-item bread styling preserves original full quality/components without a new roll or reward");
            var pending=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(pork.getItem()).getCompound(ProductionTracker.PENDING));
            check(pending.contributors().equals(java.util.Set.of(supplier.getUUID()))&&IngredientProvenance.sources(pork.getItem()).contains("minecraft:porkchop"),"blockheads toaster: transformed native recipe output carries only its actual slot supplier and raw source");
            supplier.getInventory().clearContent();for(int slot=0;slot<36;slot++)supplier.getInventory().setItem(slot,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));
            var supplierProfile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(supplier);var beforeFull=supplierProfile.save();var fixedQuality=MealStamp.read(pork.getItem());pork.setNoPickUpDelay();pork.playerTouch(supplier);
            check(!pork.isRemoved()&&pork.getItem().getCount()==1&&supplierProfile.save().equals(beforeFull)&&com.chi__you.cuisinejournal.data.StackData.read(pork.getItem()).contains(ProductionTracker.PENDING),"blockheads toaster: full native inventory leaves the physical transformed serving pending without unaccepted cooking credit");
            var afterFull=MealStamp.read(pork.getItem());check(fixedQuality!=null&&afterFull!=null&&fixedQuality.stars()==afterFull.stars()&&fixedQuality.perfect()==afterFull.perfect()&&fixedQuality.cookId().equals(afterFull.cookId()),"blockheads toaster: failed native pickup does not reroll generated quality or author");
            supplier.getInventory().clearContent();pork.playerTouch(supplier);var accepted=supplier.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.COOKED_PORKCHOP)).findFirst().orElseThrow();quality(supplier,accepted,"blockheads toaster fixture");
            check(profile.save().equals(before),"blockheads toaster: foreign transformed output pickup never awards the bread inserter");
            var after=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(supplier).save();pork.playerTouch(supplier);check(com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(supplier).save().equals(after),"blockheads toaster: a removed native item entity cannot settle twice");
        }finally{capturingEjection=false;level.getRecipeManager().replaceRecipes(originals);player.getInventory().clearContent();supplier.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos,false);}
    }
    private void blockheadsToastInsert(ServerLevel level,ServerPlayer player,BlockEntity be,ItemStack input){
        player.setItemInHand(InteractionHand.MAIN_HAND,input.copy());var pos=be.getBlockPos();
        check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false)).consumesAction()&&player.getMainHandItem().isEmpty(),"blockheads toaster: actual native right-click consumes one physical input");
    }
    private void blockheadsToasterWaitPolicy(ServerLevel level,BlockEntity be)throws Exception {
        var rollback=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();var current=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");current.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);
        try{
            var caps=new java.util.HashSet<>(original.capabilities());caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING);var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,true,original.adapter(),original.method(),caps,original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
            int before=((Number)field(be,"toastTicks")).intValue();call(be,"serverTick",level,be.getBlockPos(),be.getBlockState());check(((Number)field(be,"toastTicks")).intValue()==before-1,"blockheads toaster: disabling timed capability immediately overrides an already-cached speed request");
            rollback.run();before=((Number)field(be,"toastTicks")).intValue();call(be,"serverTick",level,be.getBlockPos(),be.getBlockState());check(((Number)field(be,"toastTicks")).intValue()==before-2,"blockheads toaster: restoring timed capability resumes passive acceleration without restarting the native timer");
        }finally{rollback.run();}
    }
    private void blockheadsKitchenMenu(ServerLevel level,ServerPlayer player,String name,int offset)throws Exception {
        var be=station(level,"cookingforblockheads:"+name,offset);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        var id=ResourceLocation.withDefaultNamespace("bread");var food=CulinaryRegistries.current().productionIdentity(id);
        var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",88,player.getInventory(),player);player.containerMenu=menu;
        try{
            for(var color:net.minecraft.world.item.DyeColor.values()){
                var station=ResourceLocation.parse("cookingforblockheads:"+color.getSerializedName()+"_cooking_table");var block=BuiltInRegistries.BLOCK.get(station);var rule=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(station);
                check(block!=net.minecraft.world.level.block.Blocks.AIR&&rule!=null&&rule.enabled()&&rule.acceptsRecipe(ResourceLocation.withDefaultNamespace("crafting"))&&com.chi__you.cuisinejournal.tracking.WorkstationRegistry.methodFor(block.defaultBlockState()).equals(com.chi__you.cuisinejournal.recipe.CookingMethod.CRAFTING),"blockheads kitchen menu: actual dyed cooking table uses explicit native crafting classification "+color);
            }
            check(field(call(menu,"getKitchen"),"activatingBlockEntity")==be,"blockheads kitchen menu: actual host-created menu retains the real activating table "+name);
            player.getInventory().clearContent();var wheat=new ItemStack(net.minecraft.world.item.Items.WHEAT,9);IngredientProvenance.sources(wheat,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));player.getInventory().setItem(0,wheat);
            long count=profile.peekMeal(food)==null?0:profile.peekMeal(food).prepared();var before=profile.save();
            var available=(List<?>)call(menu,"getAvailableCraftables");call(menu,"setCraftables",available);
            check(available.stream().anyMatch(row->{try{return ((net.minecraft.world.item.crafting.RecipeHolder<?>)call(row,"recipe",player)).id().equals(id);}catch(Exception error){throw new IllegalStateException(error);}})&&profile.save().equals(before)&&player.getInventory().getItem(0).getCount()==9,"blockheads kitchen menu: actual available-recipes discovery exposes bread without consuming or awarding progression");
            call(menu,"craft",id,List.of(),true,true);
            var bread=player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.BREAD)).toList();
            check(bread.stream().mapToInt(ItemStack::getCount).sum()==3&&player.getInventory().items.stream().noneMatch(item->item.is(net.minecraft.world.item.Items.WHEAT))&&profile.peekMeal(food).prepared()==count+3,"blockheads kitchen menu: actual bulk inventory delivery consumes nine real wheat and settles exactly three native portions");
            for(var item:bread){quality(player,item,"blockheads kitchen bulk "+name);check(IngredientProvenance.sources(item).contains("minecraft:apple"),"blockheads kitchen menu: every actual bulk output retains upstream ingredient provenance");}
            var afterBulk=profile.save();call(menu,"craft",id,List.of(),true,true);check(profile.save().equals(afterBulk)&&player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.BREAD)).mapToInt(ItemStack::getCount).sum()==3,"blockheads kitchen menu: repeated bulk command without ingredients neither creates food nor rewards");
            player.getInventory().clearContent();player.getInventory().setItem(0,new ItemStack(net.minecraft.world.item.Items.WHEAT,3));call(menu,"setCraftables",call(menu,"getAvailableCraftables"));
            call(menu,"craft",id,List.of(),false,false);var carried=menu.getCarried().copy();quality(player,carried,"blockheads kitchen cursor "+name);
            check(carried.is(net.minecraft.world.item.Items.BREAD)&&carried.getCount()==1&&player.getInventory().items.stream().allMatch(ItemStack::isEmpty)&&profile.peekMeal(food).prepared()==count+4,"blockheads kitchen menu: actual single craft delivers one settled physical serving to cursor");
            var afterCursor=profile.save();menu.setCarried(new ItemStack(net.minecraft.world.item.Items.STONE));player.getInventory().setItem(0,new ItemStack(net.minecraft.world.item.Items.WHEAT,3));call(menu,"setCraftables",call(menu,"getAvailableCraftables"));call(menu,"craft",id,List.of(),false,false);
            check(menu.getCarried().is(net.minecraft.world.item.Items.STONE)&&player.getInventory().getItem(0).getCount()==3&&profile.save().equals(afterCursor),"blockheads kitchen menu: occupied incompatible cursor preserves native rejection without input consumption or credit");menu.setCarried(ItemStack.EMPTY);
            player.getInventory().clearContent();for(int slot=0;slot<36;slot++)player.getInventory().setItem(slot,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));player.getInventory().setItem(0,new ItemStack(net.minecraft.world.item.Items.WHEAT,6));
            call(menu,"setCraftables",call(menu,"getAvailableCraftables"));long beforeOverflow=profile.peekMeal(food).prepared();ejected.clear();capturingEjection=true;
            try{call(menu,"craft",id,List.of(),true,true);}finally{capturingEjection=false;}
            var overflow=ejected.stream().filter(entity->entity.getItem().is(net.minecraft.world.item.Items.BREAD)).toList();int held=player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.BREAD)).mapToInt(ItemStack::getCount).sum();
            check(overflow.size()==1&&overflow.getFirst().getItem().getCount()==1&&held==1&&profile.peekMeal(food).prepared()==beforeOverflow+2,"blockheads kitchen menu: actual full-inventory bulk command keeps exactly two completed portions, one native overflow drop and one later freed-slot delivery");
            var dropped=overflow.getFirst();quality(player,dropped.getItem(),"blockheads kitchen native overflow "+name);check(!com.chi__you.cuisinejournal.data.StackData.read(dropped.getItem()).contains(ProductionTracker.PENDING),"blockheads kitchen menu: native overflow output is already settled once, not left as replayable pending credit");
            var afterOverflow=profile.save();player.getInventory().clearContent();player.containerMenu=player.inventoryMenu;dropped.setNoPickUpDelay();try{dropped.playerTouch(player);}finally{player.containerMenu=menu;}
            check(player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.BREAD)).mapToInt(ItemStack::getCount).sum()==1&&profile.save().equals(afterOverflow),"blockheads kitchen menu: actual later native pickup after leaving the menu cannot award an additional preparation; not fake-player network synchronization");
            kitchenMenuPolicy(player,be,menu,id);
        }finally{capturingEjection=false;menu.setCarried(ItemStack.EMPTY);menu.removed(player);player.containerMenu=player.inventoryMenu;player.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos,false);}
    }
    private void kitchenMenuPolicy(ServerPlayer player,BlockEntity be,net.minecraft.world.inventory.AbstractContainerMenu menu,ResourceLocation recipe)throws Exception {
        var rollback=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();var current=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");current.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        try{
            for(String disabled:List.of("station","item_input","item_output","menu_take","recipe_type")){
                rollback.run();var caps=new java.util.HashSet<>(original.capabilities());if(!disabled.equals("station")&&!disabled.equals("recipe_type"))caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.valueOf(disabled.toUpperCase(java.util.Locale.ROOT)));
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,!disabled.equals("station"),original.adapter(),original.method(),caps,disabled.equals("recipe_type")?java.util.Set.of(ResourceLocation.withDefaultNamespace("smelting")):original.recipeTypes(),original.sources()));current.set(null,Map.copyOf(changed));
                player.getInventory().clearContent();player.getInventory().setItem(0,new ItemStack(net.minecraft.world.item.Items.WHEAT,3));menu.setCarried(ItemStack.EMPTY);call(menu,"setCraftables",call(menu,"getAvailableCraftables"));var before=profile.save();call(menu,"craft",recipe,List.of(),false,false);
                check(menu.getCarried().is(net.minecraft.world.item.Items.BREAD)&&menu.getCarried().getCount()==1&&player.getInventory().items.stream().allMatch(ItemStack::isEmpty)&&!com.chi__you.cuisinejournal.data.StackData.has(menu.getCarried())&&profile.save().equals(before),"blockheads kitchen menu: disabling "+disabled+" keeps native physical crafting but prevents journal source/stamp/progression and stale pending credit");
            }
            rollback.run();player.getInventory().clearContent();player.getInventory().setItem(0,new ItemStack(net.minecraft.world.item.Items.WHEAT,3));menu.setCarried(ItemStack.EMPTY);call(menu,"setCraftables",call(menu,"getAvailableCraftables"));var before=profile.save();call(menu,"craft",recipe,List.of(),false,false);
            check(!profile.save().equals(before)&&MealStamp.read(menu.getCarried())!=null&&MealStamp.read(menu.getCarried()).cookId().equals(player.getUUID()),"blockheads kitchen menu: restoring live table definition resumes native completion rewards without reopening the menu");
        }finally{rollback.run();menu.setCarried(ItemStack.EMPTY);}
    }
    private void blockheadsCraft(ServerLevel level,ServerPlayer player)throws Exception {
        var kitchen=Class.forName("net.blay09.mods.cookingforblockheads.crafting.KitchenImpl").getConstructor(ItemStack.class).newInstance(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("cookingforblockheads:crafting_book"))));
        var context=Class.forName("net.blay09.mods.cookingforblockheads.crafting.CraftingContext").getConstructor(Class.forName("net.blay09.mods.cookingforblockheads.api.Kitchen"),net.minecraft.world.entity.player.Player.class).newInstance(kitchen,player);
        var holder=level.getRecipeManager().byKey(ResourceLocation.withDefaultNamespace("bread")).orElseThrow();var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        try{
            player.getInventory().clearContent();player.getInventory().setItem(0,new ItemStack(net.minecraft.world.item.Items.WHEAT,3));var before=profile.save();
            var operation=call(context,"createOperation",holder);call(operation,"prepare",false);
            check(Boolean.TRUE.equals(call(operation,"canCraft"))&&player.getInventory().getItem(0).getCount()==3&&profile.save().equals(before),"blockheads crafting: real native preparation previews available wheat without consuming or granting rewards");
            var result=(ItemStack)call(operation,"craft",player.inventoryMenu,level.registryAccess());quality(player,result,"blockheads native crafting");
            check(result.is(net.minecraft.world.item.Items.BREAD)&&result.getCount()==1&&player.getInventory().getItem(0).isEmpty(),"blockheads crafting: actual rewritten native token pipeline consumes exactly three wheat and returns one bread");
            check(IngredientProvenance.sources(result).contains("minecraft:wheat")&&!profile.save().equals(before),"blockheads crafting: consumed actual ingredients and player are retained at one real completion");
            var after=profile.save();check(player.getInventory().add(result)&&profile.save().equals(after),"blockheads crafting: receiving already-settled output cannot duplicate native completion credit");
            operation=call(context,"createOperation",holder);call(operation,"prepare",false);check(!Boolean.TRUE.equals(call(operation,"canCraft"))&&profile.save().equals(after),"blockheads crafting: insufficient native tokens remain an unrewarded failed preview");
            player.getInventory().clearContent();player.getInventory().setItem(0,new ItemStack(net.minecraft.world.item.Items.OAK_LOG));
            operation=call(context,"createOperation",level.getRecipeManager().byKey(ResourceLocation.withDefaultNamespace("oak_planks")).orElseThrow());call(operation,"prepare",false);
            check(Boolean.TRUE.equals(call(operation,"canCraft")),"blockheads crafting: actual native shapeless nonfood fixture has a real available log token");
            var planks=(ItemStack)call(operation,"craft",player.inventoryMenu,level.registryAccess());
            check(planks.is(net.minecraft.world.item.Items.OAK_PLANKS)&&planks.getCount()==4&&player.getInventory().getItem(0).isEmpty()&&!com.chi__you.cuisinejournal.data.StackData.has(planks)&&profile.save().equals(after),"blockheads crafting: actual nonfood shapeless operation consumes its input without adding journal metadata, quality or progression");
        }finally{player.getInventory().clearContent();}
    }
    private void campingGrill(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"camping:grill",65);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Camping supplier"));
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        long originalTime=level.getGameTime();var clock=(net.minecraft.world.level.storage.ServerLevelData)level.getLevelData();
        try {
            player.getInventory().clearContent();supplier.getInventory().clearContent();
            campingInsert(level,player,be,0,new ItemStack(net.minecraft.world.item.Items.BEEF));
            campingInsert(level,supplier,be,1,new ItemStack(net.minecraft.world.item.Items.CHICKEN));
            var raw=new ItemStack(net.minecraft.world.item.Items.PORKCHOP);new MealStamp(3,false,5,supplier.getUUID(),"Raw donor").write(raw);raw.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Uncooked camping return"));
            campingInsert(level,player,be,2,raw);player.setShiftKeyDown(true);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);var beforeRaw=profile.save();
            check(level.getBlockState(pos).useItemOn(ItemStack.EMPTY,level,player,InteractionHand.MAIN_HAND,campingHit(be,2)).consumesAction(),"camping grill: actual native sneak interaction withdraws a raw input");
            check(inventoryCount(player,raw)==1&&profile.save().equals(beforeRaw),"camping grill: raw return keeps every original component without cooking rewards");
            player.setShiftKeyDown(false);player.getInventory().clearContent();
            check(Boolean.TRUE.equals(call(be,"flip",0)),"camping grill: native first flip remains available");long flip=((Number)call(be,"getFlipStart",0)).longValue();
            check(!Boolean.TRUE.equals(call(be,"flip",0)),"camping grill: immediate native flip remains rejected");
            clock.setGameTime(flip+19);check(!Boolean.TRUE.equals(call(be,"flip",0)),"camping grill: native cooldown rejects second flip at19 ticks");
            clock.setGameTime(flip+20);check(Boolean.TRUE.equals(call(be,"flip",0)),"camping grill: native cooldown accepts exactly at20 ticks");clock.setGameTime(originalTime);
            com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();call(be,"cookTick",level,pos,be.getBlockState(),be);
            check(((int[])field(be,"cookingProgress"))[0]==2&&((int[])field(be,"cookingProgress"))[1]==2,"camping grill: native active recipe waits receive exactly the passive speed increment");
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"camping grill: native four-slot device serializes and restores");level.setBlockEntity(restored);be=restored;
            check(((int[])field(be,"cookingProgress"))[0]==2&&((Number)call(be,"getFlipStart",0)).longValue()==flip+20,"camping grill: native saved progress and flip timestamps survive BE reload");
            var progress=(int[])field(be,"cookingProgress");var total=(int[])field(be,"cookingTime");progress[0]=total[0]-1;progress[1]=total[1]-1;
            var beforeCook=profile.save();ejected.clear();capturingEjection=true;
            @SuppressWarnings("unchecked") var online=(Map<java.util.UUID,ServerPlayer>)field(level.getServer().getPlayerList(),"playersByUUID");
            var priorOnline=online.put(player.getUUID(),player);
            try{
                check(level.getServer().getPlayerList().getPlayer(player.getUUID())==player&&level.getServer().getPlayerList().getPlayer(supplier.getUUID())==null,"camping grill: test-only online lookup distinguishes one fake cook from offline supplier; not a network login");
                call(be,"cookTick",level,pos,be.getBlockState(),be);
            }finally{capturingEjection=false;if(priorOnline==null)online.remove(player.getUUID());else online.put(player.getUUID(),priorOnline);}
            check(ejected.size()==2&&((List<?>)call(be,"getItems")).stream().allMatch(value->((ItemStack)value).isEmpty()),"camping grill: native completion ejects exactly two real products and clears both input slots");
            var beef=ejected.stream().filter(entity->entity.getItem().is(net.minecraft.world.item.Items.COOKED_BEEF)).findFirst().orElseThrow();
            var chicken=ejected.stream().filter(entity->entity.getItem().is(net.minecraft.world.item.Items.COOKED_CHICKEN)).findFirst().orElseThrow();
            var expected=new ItemStack(net.minecraft.world.item.Items.COOKED_BEEF);callStatic("net.satisfy.camping.core.util.GrillingUtil","setGrilled",expected);
            check(com.chi__you.cuisinejournal.food.FoodVariantIdentity.sameProduct(expected,beef.getItem(),com.chi__you.cuisinejournal.food.FoodVariantIdentity.PRODUCTION_BOOKKEEPING),"camping grill: native grilled FOOD component and native data are not multiplied or stripped by journal settlement");
            check(IngredientProvenance.sources(beef.getItem())!=null&&IngredientProvenance.sources(beef.getItem()).contains("minecraft:beef"),"camping grill: exact raw ingredient source survives native automatic output");
            check(!profile.save().equals(beforeCook)&&MealStamp.read(beef.getItem())!=null&&MealStamp.read(beef.getItem()).cookId().equals(player.getUUID())
                    &&!com.chi__you.cuisinejournal.data.StackData.read(beef.getItem()).contains(ProductionTracker.PENDING),"camping grill: existing immediate-output rule settles online real maker at native production once");
            var pending=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(chicken.getItem()).getCompound(ProductionTracker.PENDING));
            check(pending.contributors().equals(java.util.Set.of(supplier.getUUID()))&&!pending.belongsTo(player.getUUID()),"camping grill: offline supplier output keeps separate pending owner instead of borrowing nearby cook");
            var afterCook=profile.save();player.getInventory().clearContent();beef.setNoPickUpDelay();beef.playerTouch(player);
            var accepted=player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.COOKED_BEEF)).findFirst().orElseThrow();quality(player,accepted,"camping grill produced pickup");
            check(profile.save().equals(afterCook),"camping grill: already settled native output pickup grants no duplicate XP");
            supplier.getInventory().clearContent();chicken.setNoPickUpDelay();chicken.playerTouch(supplier);
            var supplierFood=supplier.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.COOKED_CHICKEN)).findFirst().orElseThrow();quality(supplier,supplierFood,"camping grill offline supplier pickup");
            check(ledger(be).peek(0)==null&&profile.save().equals(afterCook),"camping grill: foreign supplier claim does not award primary cook or leave produced output ledger");
            campingInsert(level,player,be,0,new ItemStack(net.minecraft.world.item.Items.BEEF));
            var policyDevice=be;campingTimerPolicy(level,policyDevice);
            progress=(int[])field(be,"cookingProgress");total=(int[])field(be,"cookingTime");progress[0]=total[0]-2;
            ejected.clear();capturingEjection=true;try{call(be,"cookTick",level,pos,be.getBlockState(),be);}finally{capturingEjection=false;}
            check(ejected.isEmpty()&&progress[0]==total[0],"camping grill: bounded extra progress reaches native deadline without inventing an early output tick");
            capturingEjection=true;try{call(be,"cookTick",level,pos,be.getBlockState(),be);}finally{capturingEjection=false;}
            check(ejected.size()==1&&ejected.getFirst().getItem().is(net.minecraft.world.item.Items.COOKED_BEEF),"camping grill: next native deadline check produces one product without an overflowed timer");
            campingInsert(level,player,be,0,raw);var otherRaw=new ItemStack(net.minecraft.world.item.Items.SALMON);otherRaw.set(net.minecraft.core.component.DataComponents.FOOD,new net.minecraft.world.food.FoodProperties.Builder().nutrition(7).saturationModifier(.7F).build());otherRaw.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Second unfinished native component serving"));new MealStamp(4,true,5,supplier.getUUID(),"Other raw donor").write(otherRaw);campingInsert(level,supplier,be,3,otherRaw);
            var originalState=be.getBlockState();var lit=(net.minecraft.world.level.block.state.properties.BooleanProperty)originalState.getBlock().getStateDefinition().getProperty("lit");ejected.clear();capturingEjection=true;
            try{level.setBlock(pos,originalState.setValue(lit,!originalState.getValue(lit)),3);level.setBlock(pos,originalState,3);}finally{capturingEjection=false;}
            check(ejected.isEmpty()&&((List<?>)call(be,"getItems")).stream().filter(value->!((ItemStack)value).isEmpty()).count()==2,"camping grill: same-device lit state changes do not trigger the approved removal drop repair");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));var beforeBreak=profile.save();ejected.clear();capturingEjection=true;
            var previousMode=player.gameMode.getGameModeForPlayer();
            try{
                player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                check(level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS),"camping grill: destruction fixture uses survival and enabled native block loot");
                check(player.hasCorrectToolForDrops(be.getBlockState()),"camping grill: approved modern optional pickaxe tag restores actual survival harvest capability");
                check(player.gameMode.destroyBlock(pos),"camping grill: real player destroys the native device with an uncooked serving");
            }finally{capturingEjection=false;player.gameMode.changeGameModeForPlayer(previousMode);}
            var rawDrops=ejected.stream().filter(entity->entity.getItem().is(raw.getItem())).toList();
            check(profile.save().equals(beforeBreak),"camping grill: unfinished native destruction grants no fabricated cooking reward");
            check(rawDrops.size()==1&&ItemStack.isSameItemSameComponents(rawDrops.getFirst().getItem(),raw)&&level.getBlockEntity(pos)==null,"camping grill: approved actual removal repair drops exactly one unchanged unfinished serving with every native and journal component");
            var secondRaw=ejected.stream().filter(entity->entity.getItem().is(otherRaw.getItem())).toList();check(secondRaw.size()==1&&ItemStack.isSameItemSameComponents(secondRaw.getFirst().getItem(),otherRaw)&&ejected.size()==3,"camping grill: separate unfinished slot preserves its complete FOOD/name/foreign maker/perfect components without duplicate contents");
            check(ejected.stream().filter(entity->entity.getItem().is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("camping:grill")))).mapToInt(entity->entity.getItem().getCount()).sum()==1,"camping grill: actual native survival loot still returns exactly one device, separate from unfinished food");
            int drops=ejected.size();capturingEjection=true;try{originalState.onRemove(level,pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),false);}finally{capturingEjection=false;}
            check(ejected.size()==drops,"camping grill: repeated removal notification after BE cleanup cannot duplicate dropped inputs");
            player.getInventory().clearContent();for(var drop:List.of(rawDrops.getFirst(),secondRaw.getFirst())){drop.setNoPickUpDelay();drop.playerTouch(player);}check(profile.save().equals(beforeBreak),"camping grill: actual pickup of repaired raw drops grants no cooking progression");
        }finally{capturingEjection=false;clock.setGameTime(originalTime);player.setShiftKeyDown(false);supplier.setShiftKeyDown(false);player.getInventory().clearContent();supplier.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos,false);}
    }
    private net.minecraft.world.phys.BlockHitResult campingHit(BlockEntity be,int slot)throws Exception {
        var center=(net.minecraft.world.phys.Vec3)callStatic("net.satisfy.camping.core.world.block.entity.GrillBlockEntity","slotCenter",be.getBlockState(),slot);
        return new net.minecraft.world.phys.BlockHitResult(center.add(be.getBlockPos().getX(),be.getBlockPos().getY(),be.getBlockPos().getZ()),net.minecraft.core.Direction.UP,be.getBlockPos(),false);
    }
    private void campingInsert(ServerLevel level,ServerPlayer player,BlockEntity be,int slot,ItemStack input)throws Exception {
        player.setShiftKeyDown(false);player.setItemInHand(InteractionHand.MAIN_HAND,input.copy());
        check(level.getBlockState(be.getBlockPos()).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,campingHit(be,slot)).consumesAction(),"camping grill: actual native block accepts physical input in slot"+slot);
        check(player.getMainHandItem().isEmpty(),"camping grill: native placement consumes exactly one physical input");
    }
    private void campingTimerPolicy(ServerLevel level,BlockEntity be)throws Exception {
        var rollback=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();
        var field=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");field.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);
        try{
            var caps=new java.util.HashSet<>(original.capabilities());caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING);
            var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());
            changed.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,true,original.adapter(),original.method(),caps,original.recipeTypes(),original.sources()));field.set(null,Map.copyOf(changed));
            int before=((int[])field(be,"cookingProgress"))[0];call(be,"cookTick",level,be.getBlockPos(),be.getBlockState(),be);
            check(((int[])field(be,"cookingProgress"))[0]==before+1,"camping grill: disabling timed capability preserves native single-unit wait");
            rollback.run();before=((int[])field(be,"cookingProgress"))[0];call(be,"cookTick",level,be.getBlockPos(),be.getBlockState(),be);
            check(((int[])field(be,"cookingProgress"))[0]==before+2,"camping grill: restoring native definition restores passive speed on next active recipe tick");
        }finally{rollback.run();}
    }
    private void breweryProduction(ServerLevel level,ServerPlayer player,String block)throws Exception {
        var pos=new BlockPos(138,180,8);var previous=player.position();player.setPos(pos.getCenter());
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var components=new ArrayList<BlockPos>();
        try {
            var stationItem=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("brewery:"+block)));
            level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
            player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,stationItem);
            var placement=new net.minecraft.world.phys.BlockHitResult(pos.below().getCenter(),net.minecraft.core.Direction.UP,pos.below(),false);
            check(stationItem.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,placement)).consumesAction(),"brewery: actual BlockItem builds native multiblock "+block);
            var be=java.util.Objects.requireNonNull(level.getBlockEntity(pos));
            @SuppressWarnings("unchecked") var parts=(java.util.Set<BlockPos>)call(be,"getComponents");components.addAll(parts);
            check(parts.size()==5&&parts.contains(pos),"brewery: native structure records all five placed components");
            var oven=parts.stream().filter(part->BuiltInRegistries.BLOCK.getKey(level.getBlockState(part).getBlock()).getPath().equals("brew_oven")).findFirst().orElseThrow();
            var timer=parts.stream().filter(part->BuiltInRegistries.BLOCK.getKey(level.getBlockState(part).getBlock()).getPath().equals("brew_timer")).findFirst().orElseThrow();
            var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.NORTH,pos,false);
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
            check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction()&&player.getMainHandItem().is(net.minecraft.world.item.Items.BUCKET),"brewery: native filling consumes water bucket and returns empty bucket");
            var recipe=recipe(level,"brewery:brewing/barley_beer");
            for(var ingredient:recipe.getIngredients()){
                player.setItemInHand(InteractionHand.MAIN_HAND,ingredient.getItems()[0].copyWithCount(1));
                check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction()&&player.getMainHandItem().isEmpty(),"brewery: actual native kettle insertion consumes one real recipe ingredient");
            }
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.COAL,2));
            check(level.getBlockState(oven).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(oven.getCenter(),net.minecraft.core.Direction.NORTH,oven,false)).consumesAction()&&player.getMainHandItem().getCount()==1,"brewery: native oven ignition consumes one real coal, not a culinary ingredient");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            check(level.getBlockState(timer).useWithoutItem(level,player,new net.minecraft.world.phys.BlockHitResult(timer.getCenter(),net.minecraft.core.Direction.NORTH,timer,false)).consumesAction()&&Boolean.TRUE.equals(call(be,"isStarted")),"brewery: actual native timer interaction starts the supplied multiblock");
            set(be,"timeToNextEvent",10000);call(be,"tick",level,pos,be.getBlockState(),be);
            check(((Number)field(be,"brewTime")).intValue()==1,"brewery: manual event brewing remains native+1 despite active cooking-speed provider");
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"brewery: native in-progress multiblock serialization restores controller");level.setBlockEntity(restored);be=restored;
            check(((Number)field(be,"brewTime")).intValue()==1&&Boolean.TRUE.equals(call(be,"isStarted"))&&((java.util.Set<?>)call(be,"getComponents")).size()==5,"brewery: native timer, start and components persist with input ownership");
            int nativeMaximum=((Number)call(be,"maxBrewTime")).intValue();
            // Exercise native completion boundary, not a claim that full timed event gameplay was played.
            set(be,"brewTime",nativeMaximum);set(be,"solved",4);set(be,"totalEvents",4);
            var beforeProduction=profile.save();call(be,"tick",level,pos,be.getBlockState(),be);
            var beer=(ItemStack)field(be,"beer");int expected=block.startsWith("netherite")?3:5;
            check(beer.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("brewery:beer_barley")))&&beer.getCount()==expected,"brewery: native completion preserves material/event-count output quantity "+expected);
            check(((Number)callStatic("net.satisfy.brewery.core.item.DrinkBlockItem","getQuality",beer)).intValue()==3,"brewery: native ordinary best grade remains three without changing new special-grade policy");
            check(((net.minecraft.world.Container)be).isEmpty(),"brewery: native completion consumes exactly the three actual ingredients");
            var batch=ledger(be).peek(100);
            check(batch!=null&&batch.count()==expected&&batch.contributors().equals(java.util.Set.of(player.getUUID()))&&batch.ingredients().size()==3&&batch.ingredients().stream().noneMatch(identity->identity.startsWith("minecraft:coal|")||identity.startsWith("minecraft:water_bucket|")),"brewery: exact output ledger preserves only real ingredient maker, not water or fuel (batch="+batch+", player="+player.getUUID()+")");
            check(profile.save().equals(beforeProduction),"brewery: merely completing brew fixes author/quality but grants no uncollected cooking XP");
            var completedSave=be.saveWithFullMetadata(level.registryAccess());restored=BlockEntity.loadStatic(pos,be.getBlockState(),completedSave,level.registryAccess());
            check(restored!=null,"brewery: native completed beer buffer and provenance survive BE save/load");level.setBlockEntity(restored);be=restored;beer=(ItemStack)field(be,"beer");
            var preview=(ItemStack)call(be,"peekBeer");var snapshot=profile.save();var ledgerBefore=ledger(be).save();
            check(preview!=null&&preview.getCount()==1&&((ItemStack)field(be,"beer")).getCount()==expected&&ledger(be).save().equals(ledgerBefore)&&profile.save().equals(snapshot),"brewery: real peek is strictly read-only and awards no production");
            player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.DIRT));
            level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit);
            check(((ItemStack)field(be,"beer")).getCount()==expected&&ledger(be).save().equals(ledgerBefore)&&profile.save().equals(snapshot),"brewery: wrong native container cannot withdraw a beer or consume credit");
            var mug=(net.minecraft.world.item.Item)callStatic("net.satisfy.brewery.core.item.DrinkBlockItem","getContainer",preview);
            player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(mug,2));
            check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"brewery: actual correct-container use withdraws native one cup");
            var first=player.getInventory().items.stream().filter(item->item.is(preview.getItem())).findFirst().orElseThrow().copy();quality(player,first,"brewery");
            check(first.getCount()==1&&player.getMainHandItem().getCount()==1&&((ItemStack)field(be,"beer")).getCount()==expected-1&&ledger(be).peek(100).count()==expected-1,"brewery: native serving consumes one container, product and pending ledger portion only");
            check(!com.chi__you.cuisinejournal.data.StackData.read(first).contains(ProductionTracker.PENDING)&&!profile.save().equals(snapshot),"brewery: accepted one-cup delivery commits once and clears returned pending credit");
            for(int i=0;i<36;i++)player.getInventory().setItem(i,new ItemStack(net.minecraft.world.item.Items.STONE,64));
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(mug,2));var beforeFull=profile.save();ejected.clear();capturingEjection=true;
            try{level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit);}finally{capturingEjection=false;}
            check(profile.save().equals(beforeFull)&&ejected.size()==1&&ejected.getFirst().getItem().is(preview.getItem())&&com.chi__you.cuisinejournal.data.StackData.read(ejected.getFirst().getItem()).contains(ProductionTracker.PENDING),"brewery: full inventory ejects exactly one pending beer without early cooking credit");
            var entity=ejected.getFirst();var originalStamp=MealStamp.read(entity.getItem());player.getInventory().clearContent();entity.setNoPickUpDelay();entity.playerTouch(player);
            var recovered=player.getInventory().items.stream().filter(item->item.is(preview.getItem())).findFirst().orElseThrow();quality(player,recovered,"brewery overflow pickup");
            check(originalStamp.equals(MealStamp.read(recovered))&&!profile.save().equals(beforeFull),"brewery: delayed pickup grants one serving without rerolling its produced grade or author");
            var once=profile.save();entity.playerTouch(player);check(profile.save().equals(once),"brewery: already collected overflow entity cannot grant credit twice");
            var restoreRules=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();
            try {
                var definition=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()));
                var caps=new java.util.HashSet<>(definition.capabilities());caps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.RIGHT_CLICK_TAKE);
                var rules=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());
                rules.put(definition.block(),new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(definition.block(),definition.enabled(),definition.adapter(),definition.method(),caps,definition.recipeTypes(),definition.sources()));
                var field=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");field.setAccessible(true);field.set(null,Map.copyOf(rules));
                player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(mug,2));var beforeDisabled=profile.save();int left=((ItemStack)field(be,"beer")).getCount();
                level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit);
                var disabled=player.getInventory().items.stream().filter(item->item.is(preview.getItem())).findFirst().orElseThrow();
                check(disabled.getCount()==1&&((ItemStack)field(be,"beer")).getCount()==left-1&&profile.save().equals(beforeDisabled),"brewery: disabling right-click credit keeps native one-cup collection without progression");
                check(MealStamp.read(disabled).cookId().equals(player.getUUID())&&!com.chi__you.cuisinejournal.data.StackData.read(disabled).contains(ProductionTracker.PENDING),"brewery: disabled claim keeps original produced author/grade but cannot replay pending rewards");
            }finally{restoreRules.run();}
            for(int cup=0;cup<expected&&!((ItemStack)field(be,"beer")).isEmpty();cup++){
                player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(mug,2));
                level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit);
            }
            var emptyProfile=profile.save();
            check(((ItemStack)field(be,"beer")).isEmpty()&&ledger(be).peek(100)==null&&call(be,"getBeer")==null&&profile.save().equals(emptyProfile),"brewery: final native cup empties buffer and ledger; empty getBeer grants no extra reward");
        } finally {player.getInventory().clearContent();player.setPos(previous);for(var part:components)level.removeBlock(part,false);level.removeBlock(pos,false);level.removeBlock(pos.below(),false);}
    }
    private void beachPalmBar(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"beachparty:palm_bar",60);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        try {
            var recipe=recipe(level,"beachparty:palm_bar_mixing/honey_cocktail");var inventory=(net.minecraft.world.Container)be;var initial=inventory;
            operation(player,be,()->{for(int i=0;i<recipe.getIngredients().size();i++)initial.setItem(i+1,recipe.getIngredients().get(i).getItems()[0].copyWithCount(1));});
            inventory.setItem(0,new ItemStack(net.minecraft.world.item.Items.STONE,64));com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
            call(be,"tick",level,pos,be.getBlockState(),be);
            check(((Number)field(be,"shakingTime")).intValue()==0&&inventory.getItem(1).getCount()==1,"beach bar: blocked native output resets waiting and preserves actual inputs");
            inventory.setItem(0,ItemStack.EMPTY);call(be,"tick",level,pos,be.getBlockState(),be);
            check(((Number)field(be,"shakingTime")).intValue()==2&&((Number)field(be,"totalShakingTime")).intValue()==50,"beach bar: successful native passive wait doubles within its original50-tick duration");
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"beach bar: native in-progress block entity serialization restores device");level.setBlockEntity(restored);be=restored;inventory=(net.minecraft.world.Container)be;
            check(((Number)field(be,"shakingTime")).intValue()==2,"beach bar: native saved wait survives reload unchanged");
            letsDoTimerPolicy(level,be,"shakingTime",()->call(beachDevice(level,pos),"tick",level,pos,level.getBlockState(pos),beachDevice(level,pos)));
            set(be,"shakingTime",49);call(be,"tick",level,pos,be.getBlockState(),be);
            var result=inventory.getItem(0);
            check(result.is(recipe.getResultItem(level.registryAccess()).getItem())&&result.getCount()==1&&((Number)field(be,"shakingTime")).intValue()==0,"beach bar: native completion produces exactly one real cocktail and resets progress");
            check(inventory.getItem(1).isEmpty()&&inventory.getItem(2).isEmpty()&&inventory.getItem(3).is(net.minecraft.world.item.Items.BUCKET),"beach bar: actual honeycomb, ice and milk consume once and native milk bucket remains a bucket");
            var batch=ledger(be).peek(0);
            check(batch!=null&&batch.count()==1&&batch.contributors().equals(java.util.Set.of(player.getUUID()))&&batch.ingredients().size()==3,"beach bar: real produced batch remembers exact consumed inputs and only the actual maker");
            var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Beach supplier"));var inputInventory=inventory;
            operation(supplier,be,()->{for(int i=0;i<recipe.getIngredients().size();i++){
                var input=recipe.getIngredients().get(i).getItems()[0].copyWithCount(1);new MealStamp(3,false,5,supplier.getUUID(),"Second supplier").write(input);inputInventory.setItem(i+1,input);
            }});
            set(be,"shakingTime",49);call(be,"tick",level,pos,be.getBlockState(),be);
            batch=ledger(be).peek(0);
            check(inventory.getItem(0).getCount()==2&&batch!=null&&batch.count()==2&&batch.belongsTo(player.getUUID())&&batch.belongsTo(supplier.getUUID()),"beach bar: repeated native output keeps both physical products and contributor union despite different stamped inputs");
            var effects=com.chi__you.cuisinejournal.food.ModFoodCompat.previewEffects(inventory.getItem(0));var nativeComponent=inventory.getItem(0).get(net.minecraft.core.component.DataComponents.FOOD);
            check(nativeComponent==null||com.chi__you.cuisinejournal.food.FoodPropertiesAccess.effects(nativeComponent).stream().filter(pair->pair.getSecond()>=1).allMatch(pair->effects.contains(pair.getFirst())),"beach bar: native guaranteed cocktail effects remain visible without rewriting host values");
            var expected=inventory.getItem(0).copy();
            var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",65,player.getInventory(),player);player.containerMenu=menu;
            var outputInventory=inventory;var output=menu.slots.stream().filter(slot->slot.container==outputInventory&&slot.getContainerSlot()==0).findFirst().orElseThrow();
            menu.clicked(output.index,1,net.minecraft.world.inventory.ClickType.PICKUP,player);
            var first=menu.getCarried().copy();quality(player,first,"beach bar");
            check(first.getCount()==1&&inventory.getItem(0).getCount()==1&&ledger(be).peek(0).count()==1,"beach bar: actual half-stack pickup settles only one produced serving");
            check(com.chi__you.cuisinejournal.food.FoodVariantIdentity.sameProduct(expected,first,com.chi__you.cuisinejournal.food.FoodVariantIdentity.PRODUCTION_BOOKKEEPING),"beach bar: quality claim preserves native cocktail components");
            menu.setCarried(ItemStack.EMPTY);
            var otherMenu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",66,supplier.getInventory(),supplier);supplier.containerMenu=otherMenu;
            var other=otherMenu.slots.stream().filter(slot->slot.container==outputInventory&&slot.getContainerSlot()==0).findFirst().orElseThrow();
            otherMenu.clicked(other.index,0,net.minecraft.world.inventory.ClickType.PICKUP,supplier);quality(supplier,otherMenu.getCarried(),"beach bar shared supplier");
            check(otherMenu.getCarried().getCount()==1&&inventory.getItem(0).isEmpty()&&ledger(be).peek(0)==null,"beach bar: second actual contributor takes only the remaining serving and clears ledger");
            otherMenu.setCarried(ItemStack.EMPTY);supplier.containerMenu=supplier.inventoryMenu;supplier.getInventory().clearContent();
        }finally{player.containerMenu=player.inventoryMenu;player.setPos(previous);level.removeBlock(pos,false);}
    }
    private void beachFridge(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"beachparty:mini_fridge",61);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var before=profile.save();
        try {
            var recipe=recipe(level,"beachparty:mini_fridge_freezing/blue_ice");var inventory=(net.minecraft.world.Container)be;var inputs=inventory;
            operation(player,be,()->inputs.setItem(1,recipe.getIngredients().getFirst().getItems()[0].copyWithCount(2)));
            inventory.setItem(0,new ItemStack(net.minecraft.world.item.Items.STONE,64));com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();call(be,"tick",level,pos,be.getBlockState(),be);
            check(((Number)field(be,"fermentationTime")).intValue()==0&&inventory.getItem(1).getCount()==2,"beach fridge: actual blocked output consumes no freezing input and keeps native reset");
            inventory.setItem(0,ItemStack.EMPTY);call(be,"tick",level,pos,be.getBlockState(),be);
            int duration=((Number)call(recipe,"getCraftingTime")).intValue();
            check(((Number)field(be,"fermentationTime")).intValue()==2&&((Number)field(be,"totalFermentationTime")).intValue()==duration,"beach fridge: native recipe-specific freezing duration controls accelerated passive wait");
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"beach fridge: native in-progress BE serialization restores freezer");level.setBlockEntity(restored);be=restored;inventory=(net.minecraft.world.Container)be;
            check(((Number)field(be,"fermentationTime")).intValue()==2&&inventory.getItem(1).getCount()==2,"beach fridge: real saved wait and input quantity survive native reload");
            letsDoTimerPolicy(level,be,"fermentationTime",()->call(beachDevice(level,pos),"tick",level,pos,level.getBlockState(pos),beachDevice(level,pos)));
            set(be,"fermentationTime",duration-1);call(be,"tick",level,pos,be.getBlockState(),be);
            check(inventory.getItem(0).is(net.minecraft.world.item.Items.BLUE_ICE)&&inventory.getItem(0).getCount()==recipe.getResultItem(level.registryAccess()).getCount()&&inventory.getItem(1).getCount()==1,"beach fridge: native completion transforms exactly one input and preserves configured output quantity");
            var batch=ledger(be).peek(0);
            check(batch!=null&&batch.belongsTo(player.getUUID())&&batch.ingredients().stream().anyMatch(identity->identity.startsWith("minecraft:packed_ice|")),"beach fridge: source owner and real freezing ingredient survive native reload/completion");
            call(be,"tick",level,pos,be.getBlockState(),be);
            check(((Number)field(be,"fermentationTime")).intValue()==0&&inventory.getItem(0).getCount()==1&&inventory.getItem(1).getCount()==1,"beach fridge: original nonempty-output pause is preserved without forced stacking or lost inputs");
            var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",67,player.getInventory(),player);player.containerMenu=menu;
            var container=inventory;var output=menu.slots.stream().filter(slot->slot.container==container&&slot.getContainerSlot()==0).findFirst().orElseThrow();
            menu.clicked(output.index,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
            check(menu.getCarried().is(net.minecraft.world.item.Items.BLUE_ICE)&&menu.getCarried().getCount()==1&&MealStamp.read(menu.getCarried())==null,"beach fridge: real menu returns native nonfood product without an invented dish quality");
            menu.setCarried(ItemStack.EMPTY);operation(player,be,()->{});
            check(ledger(be).peek(0)==null,"beach fridge: removed nonfood output reconciles without residual claimable batch");
            call(be,"tick",level,pos,be.getBlockState(),be);check(((Number)field(be,"fermentationTime")).intValue()==2,"beach fridge: clearing output permits next native accelerated recipe");
            set(be,"fermentationTime",duration-1);call(be,"tick",level,pos,be.getBlockState(),be);
            check(inventory.getItem(1).isEmpty()&&inventory.getItem(0).is(net.minecraft.world.item.Items.BLUE_ICE)&&inventory.getItem(0).getCount()==1,"beach fridge: second completion consumes only the final native input");
            check(inventory.getItem(0).get(net.minecraft.core.component.DataComponents.FOOD)==null&&profile.save().equals(before),"beach fridge: freezing ice never adds edibility, cooking XP or meal progress");
        }finally{player.containerMenu=player.inventoryMenu;player.setPos(previous);level.removeBlock(pos,false);}
    }
    private static BlockEntity beachDevice(ServerLevel level,BlockPos pos){return java.util.Objects.requireNonNull(level.getBlockEntity(pos));}
    private void letsDoTimerPolicy(ServerLevel level,BlockEntity be,String timer,Action nativeTick)throws Exception {
        var restore=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();
        var field=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");field.setAccessible(true);
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(id);
        int started=((Number)field(be,timer)).intValue();
        try {
            com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();nativeTick.run();
            check(((Number)field(be,timer)).intValue()==started+2,"letsdo timer policy: enabled native tick fills the speed cache for "+id);
            var disabledCaps=new java.util.HashSet<>(original.capabilities());disabledCaps.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING);
            for(int policy=0;policy<4;policy++){
                var rules=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());
                var caps=policy==0?disabledCaps:original.capabilities();
                var adapter=policy==2?com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Adapter.COOKING_POT:original.adapter();
                var types=policy==3?java.util.Set.of(ResourceLocation.parse("test:other_recipe")):original.recipeTypes();
                rules.put(id,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(id,policy!=1,adapter,original.method(),caps,types,original.sources()));field.set(null,Map.copyOf(rules));
                int before=((Number)field(be,timer)).intValue();nativeTick.run();
                check(((Number)field(be,timer)).intValue()==before+1,"letsdo timer policy: cached speed cannot bypass native-only policy"+policy+" on "+id);
            }
            restore.run();int before=((Number)field(be,timer)).intValue();nativeTick.run();
            check(((Number)field(be,timer)).intValue()==before+2,"letsdo timer policy: restoring definition re-enables the next native wait increment on "+id);
        }finally{restore.run();}
    }
    private void herbalKettle(ServerLevel level,ServerPlayer player,String block)throws Exception {
        var be=station(level,block,56);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        try {
            check(true,"herbal kettle: actual native device "+block);
            var recipe=recipe(level,"herbalbrews:kettle_brewing/green_tea");
            var inventory=(net.minecraft.world.Container)be;
            var initialInventory=inventory;
            operation(player,be,()->{for(int i=0;i<recipe.getIngredients().size();i++)initialInventory.setItem(i+1,recipe.getIngredients().get(i).getItems()[0].copyWithCount(2));});
            inventory.setItem(6,new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));inventory.setItem(7,new ItemStack(net.minecraft.world.item.Items.BLAZE_POWDER,3));
            level.setBlock(pos.below(),BuiltInRegistries.BLOCK.get(ResourceLocation.parse("herbalbrews:stove")).defaultBlockState(),3);
            com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
            call(be,"tick",level,pos,be.getBlockState());
            check(((Number)call(be,"getWaterLevel")).intValue()==50&&inventory.getItem(6).is(net.minecraft.world.item.Items.BUCKET),"herbal kettle: native large water fill adds50 and returns its bucket without acceleration");
            check(((Number)call(be,"getHeatLevel")).intValue()==65&&inventory.getItem(7).getCount()==2,"herbal kettle: native stove base30 plus one heat item35 stays exact");
            call(be,"tick",level,pos,be.getBlockState());
            int duration=((Number)call(recipe,"getRequiredDuration")).intValue();
            check(((Number)field(be,"requiredDuration")).intValue()==duration&&((Number)field(be,"cookingTime")).intValue()==0,"herbal kettle: native recipe initializes its configured wait before progress");
            check(((Number)call(be,"getHeatLevel")).intValue()==100&&inventory.getItem(7).getCount()==1,"herbal kettle: native heat item processing remains one per tick and caps at100");
            set(be,"heatDecreaseCounter",199);call(be,"tick",level,pos,be.getBlockState());
            check(((Number)field(be,"cookingTime")).intValue()==2&&((Number)call(be,"getHeatLevel")).intValue()==99&&((Number)field(be,"heatDecreaseCounter")).intValue()==0,"herbal kettle: only brewing wait doubles while native200-tick heat decay subtracts one");
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"herbal kettle: native in-progress BE can serialize and restore");
            level.setBlockEntity(restored);be=restored;inventory=(net.minecraft.world.Container)be;
            check(((Number)field(be,"cookingTime")).intValue()==2&&((Number)call(be,"getWaterLevel")).intValue()==50&&((Number)call(be,"getHeatLevel")).intValue()==99,"herbal kettle: native saved progress, water and heat survive unchanged");
            inventory.setItem(0,new ItemStack(net.minecraft.world.item.Items.STONE,64));
            call(be,"tick",level,pos,be.getBlockState());
            check(((Number)field(be,"cookingTime")).intValue()==0&&inventory.getItem(1).getCount()==2&&((Number)call(be,"getWaterLevel")).intValue()==50,"herbal kettle: blocked output resets wait without consuming recipe inputs or water");
            inventory.setItem(0,ItemStack.EMPTY);set(be,"cookingTime",duration-1);
            call(be,"tick",level,pos,be.getBlockState());
            var result=inventory.getItem(0).copy();
            int requiredWater=((Number)call(recipe,"getRequiredWater")).intValue();
            check(result.is(recipe.getResultItem(level.registryAccess()).getItem())&&result.getCount()==1&&inventory.getItem(1).getCount()==1&&inventory.getItem(2).getCount()==1,"herbal kettle: actual native brew consumes one of each real ingredient and makes one tea");
            check(((Number)call(be,"getWaterLevel")).intValue()==50-requiredWater,"herbal kettle: actual native craft consumes exactly configured water");
            var contents=result.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
            check(contents!=null&&contents.hasEffects(),"herbal kettle: native brew writes real POTION_CONTENTS rather than removed effect NBT");
            var effects=com.chi__you.cuisinejournal.food.LetsDoFood.effects(result,true);
            var nativeEffects=new ArrayList<net.minecraft.world.effect.MobEffectInstance>();contents.forEachEffect(effect->nativeEffects.add(new net.minecraft.world.effect.MobEffectInstance(effect)));
            check(nativeEffects.stream().allMatch(effects::contains),"herbal kettle: guaranteed preview includes each exact native component effect");
            check(com.chi__you.cuisinejournal.food.FoodVariantIdentity.hasVariant(result),"herbal kettle: actual component-bearing tea requests an owned-stack variant query");
            var variant=result.copy();com.chi__you.cuisinejournal.data.StackData.replace(variant,null);
            check(com.chi__you.cuisinejournal.food.FoodVariantIdentity.hasVariant(variant),"herbal kettle: native potion-only variants stay distinguishable even without journal NBT");
            String digest=com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(variant);
            variant.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS,contents.withEffectAdded(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING,123)));
            check(!digest.equals(com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(variant)),"herbal kettle: distinct native potion effect components never share a query cache key");
            var batch=ledger(be).peek(0);
            check(batch!=null&&batch.belongsTo(player.getUUID())&&batch.count()==1&&batch.ingredients().size()==2&&batch.ingredients().stream().noneMatch(identity->identity.startsWith("minecraft:blaze_powder|")||identity.startsWith("minecraft:water_bucket|")),"herbal kettle: real ingredient owner persists across save, excluding heating and refill resources");
            set(be,"cookingTime",duration-1);call(be,"tick",level,pos,be.getBlockState());
            check(inventory.getItem(0).getCount()==2&&ledger(be).peek(0).count()==2,"herbal kettle: repeated native brew preserves two buffered products and exact pending ledger");
            check(inventory.getItem(0).get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).equals(contents),"herbal kettle: journal bookkeeping never changes native potion components during stacking");
            var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",63,player.getInventory(),player);player.containerMenu=menu;
            var container=inventory;var output=menu.slots.stream().filter(slot->slot.container==container&&slot.getContainerSlot()==0).findFirst().orElseThrow();
            menu.clicked(output.index,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
            var taken=menu.getCarried().copy();quality(player,taken,"herbal kettle");
            check(taken.getCount()==2&&inventory.getItem(0).isEmpty()&&ledger(be).peek(0)==null,"herbal kettle: real menu withdrawal settles both servings once");
            check(taken.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).equals(contents),"herbal kettle: actual claimed tea retains exact host effects after quality stamp");
            var received=ItemStack.parse(level.registryAccess(),taken.save(level.registryAccess())).orElseThrow();
            check(ItemStack.isSameItemSameComponents(taken,received),"herbal kettle: saved claimed tea preserves native components, cook and sources");
            menu.setCarried(ItemStack.EMPTY);
            herbalConsumption(level,player,taken);
            herbalCupStorage(level,player,taken,pos.offset(0,0,3));
            level.removeBlock(pos.below(),false);set(be,"heatDecreaseCounter",32);call(be,"tick",level,pos,be.getBlockState());
            check(((Number)call(be,"getHeatLevel")).intValue()==34&&inventory.getItem(7).isEmpty(),"herbal kettle: removing stove keeps native reset, one heat-item35 fallback and one cooling tick loss");
        }finally{player.containerMenu=player.inventoryMenu;player.removeAllEffects();player.setPos(previous);level.removeBlock(pos,false);level.removeBlock(pos.below(),false);}
    }
    private void herbalCupStorage(ServerLevel level,ServerPlayer player,ItemStack tea,BlockPos pos)throws Exception {
        var mode=com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.get();
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var before=profile.save();
        try {
            for(String selected:List.of("vanilla","valheim")){
                com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set(selected);
                var original=tea.copyWithCount(1);
                original.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Component-preserved herbal cup"));
                original.set(net.minecraft.core.component.DataComponents.FOOD,new net.minecraft.world.food.FoodProperties.Builder().nutrition(7).saturationModifier(.4F).alwaysEdible().build());
                var stamp=new MealStamp(4,true,5,new java.util.UUID(0,706),"Original tea cook");stamp.write(original);
                player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,original.copy());
                level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
                var hit=new net.minecraft.world.phys.BlockHitResult(pos.below().getCenter(),net.minecraft.core.Direction.UP,pos.below(),false);
                check(player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,hit)).consumesAction(),"herbal cup: real native drink BlockItem placement succeeds in "+selected);
                check(player.getMainHandItem().isEmpty(),"herbal cup: native placement consumes exactly one tea");
                var state=level.getBlockState(pos);var cup=level.getBlockEntity(pos);
                check(cup!=null&&cup.getClass().getName().equals("net.satisfy.herbalbrews.core.blocks.entity.DrinkBlockEntity"),"herbal cup: actual native placed cup owns its original block entity");
                var nativePotion=cup.components().get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
                check(nativePotion!=null&&nativePotion.equals(original.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS)),"herbal cup: host-native placement retains its own potion component unchanged");
                var saved=cup.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,state,saved,level.registryAccess());
                check(restored!=null&&restored.components().get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).equals(nativePotion),"herbal cup: native BE potion components survive actual registry-aware serialization");
                level.setBlockEntity(restored);reloadPlacedVariants(level);
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));ejected.clear();capturingEjection=true;
                try{check(player.gameMode.destroyBlock(pos),"herbal cup: actual server player destruction executes native cup-return path");}finally{capturingEjection=false;}
                var items=ejected.stream().map(entity->entity.getItem().copy()).toList();
                check(items.size()==1&&items.getFirst().getCount()==1&&ItemStack.isSameItemSameComponents(items.getFirst(),original),"herbal cup: break returns exactly one tea with original foreign cook, stars, name, food and potion components");
                check(com.chi__you.cuisinejournal.tracking.PlacedFoodVariants.stored(level,pos).isEmpty(),"herbal cup: successful native destruction clears old stored physical serving");
                player.getInventory().clearContent();ejected.getFirst().setNoPickUpDelay();ejected.getFirst().playerTouch(player);
                check(inventoryCount(player,original)==1&&profile.save().equals(before),"herbal cup: actual pickup preserves the source item without reroll, extra portions or cooking XP");
                com.chi__you.cuisinejournal.tracking.PlacedDataCleanup.flush();
            }
        }finally{capturingEjection=false;com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set(mode);player.getInventory().clearContent();level.removeBlock(pos,false);level.removeBlock(pos.below(),false);com.chi__you.cuisinejournal.tracking.PlacedDataCleanup.flush();}
    }
    private void herbalConsumption(ServerLevel level,ServerPlayer player,ItemStack tea){
        var oldMode=com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.get();var settings=com.chi__you.cuisinejournal.config.ConfigManager.server();boolean nativeEffects=settings.foodEffects.enabled;
        try {
            com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set("vanilla");settings.foodEffects.enabled=true;player.removeAllEffects();
            var sample=tea.copyWithCount(2);com.chi__you.cuisinejournal.data.StackData.remove(sample,MealStamp.ROOT);
            var contents=sample.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS,net.minecraft.world.item.alchemy.PotionContents.EMPTY)
                    .withEffectAdded(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING,123));
            sample.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS,contents);
            var remaining=sample.finishUsingItem(level,player);
            check(remaining.getCount()==1&&player.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING)&&player.getEffect(net.minecraft.world.effect.MobEffects.GLOWING).getDuration()==123,"herbal tea: actual two-stack native consumption applies exact component effect and consumes one");
            player.removeAllEffects();settings.foodEffects.enabled=false;
            sample=tea.copyWithCount(2);sample.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS,contents);sample.finishUsingItem(level,player);
            check(!player.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING),"herbal tea: disabled native effects blocks real host component application");
            settings.foodEffects.enabled=true;player.removeAllEffects();
            sample=tea.copyWithCount(1);com.chi__you.cuisinejournal.data.StackData.remove(sample,MealStamp.ROOT);sample.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS,contents);
            var last=sample.finishUsingItem(level,player);
            check(sample.isEmpty()&&player.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING)&&player.getEffect(net.minecraft.world.effect.MobEffects.GLOWING).getDuration()==123,"herbal tea repair: native final bottle applies the original exact component effect after consuming only one source");
            player.removeAllEffects();settings.foodEffects.enabled=false;sample=tea.copyWithCount(1);sample.set(net.minecraft.core.component.DataComponents.POTION_CONTENTS,contents);sample.finishUsingItem(level,player);
            check(!player.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING),"herbal tea repair: final-bottle snapshot still respects disabled native-food effects");
        }finally{settings.foodEffects.enabled=nativeEffects;com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set(oldMode);player.removeAllEffects();}
    }
    private void herbalLeaves(ServerLevel level,ServerPlayer player)throws Exception {
        var previous=player.position();var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var before=profile.save();
        try {
            for(String[] pair:List.of(new String[]{"green_tea_leaf_block","dried_out_green_tea_leaf_block"},new String[]{"mixed_tea_leaf_block","oolong_tea_leaf_block"},new String[]{"dried_green_tea_leaf_block","black_tea_leaf_block"})){
                var be=station(level,"herbalbrews:"+pair[0],58);var pos=be.getBlockPos();player.setPos(pos.getCenter());
                try {
                    int duration=com.chi__you.cuisinejournal.tracking.LetsDoSpeed.dryingDuration();
                    check(duration>1,"herbal leaves: native configured drying duration is available");
                    com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
                    call(be,"tick",level,pos,be.getBlockState(),be);check(((Number)field(be,"timer")).intValue()==2,"herbal leaves: passive native stage wait receives cooking speed for "+pair[0]);
                    var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());
                    check(restored!=null,"herbal leaves: native staged BE save/load succeeds");level.setBlockEntity(restored);be=restored;
                    check(((Number)field(be,"timer")).intValue()==2,"herbal leaves: native saved timer is preserved");
                    for(int stage=0;stage<5;stage++){
                        set(be,"timer",duration-1);call(be,"tick",level,pos,be.getBlockState(),be);
                        var state=level.getBlockState(pos);
                        if(stage<4)check(state.is(BuiltInRegistries.BLOCK.get(ResourceLocation.parse("herbalbrews:"+pair[0])))&&state.getValue((net.minecraft.world.level.block.state.properties.IntegerProperty)state.getBlock().getStateDefinition().getProperty("drying"))==stage+1
                                &&((Number)field(be,"timer")).intValue()==0,"herbal leaves: accelerated wait advances exactly one native drying stage and resets timer");
                        else check(state.is(BuiltInRegistries.BLOCK.get(ResourceLocation.parse("herbalbrews:"+pair[1]))),"herbal leaves: fifth native wait produces configured final block "+pair[1]);
                    }
                    check(com.chi__you.cuisinejournal.recipe.LetsDoRecipes.preparations().stream().anyMatch(recipe->recipe.masteryTarget().equals(ResourceLocation.parse("herbalbrews:"+pair[1]))),"herbal leaves: catalogue retains the real native drying relationship");
                }finally{level.removeBlock(pos,false);}
            }
            check(profile.save().equals(before),"herbal leaves: passive raw tea-leaf preparation invents no player cooking reward");
        }finally{player.setPos(previous);}
    }
    private void farmCharmTopGrill(ServerLevel level,ServerPlayer player,String block)throws Exception {
        var be=station(level,block,52);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(new java.util.UUID(0,705),"Top grill supplier"));
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        long originalTime=level.getGameTime();var clock=(net.minecraft.world.level.storage.ServerLevelData)level.getLevelData();
        try {
            check(true,"farm top grill: actual inherited device "+block+" class "+be.getClass().getName());
            player.getInventory().clearContent();supplier.getInventory().clearContent();
            var beef=new ItemStack(net.minecraft.world.item.Items.BEEF);beef.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Actual top-grill beef"));
            var chicken=new ItemStack(net.minecraft.world.item.Items.CHICKEN);
            topGrillInsert(level,player,be,0,beef);topGrillInsert(level,supplier,be,1,chicken);
            var raw=new ItemStack(net.minecraft.world.item.Items.PORKCHOP);new MealStamp(2,false,5,supplier.getUUID(),"Uncooked donor").write(raw);
            raw.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Uncooked return"));
            topGrillInsert(level,player,be,2,raw);var beforeRaw=profile.save();
            player.getInventory().clearContent();player.setShiftKeyDown(true);
            check(level.getBlockState(pos).useWithoutItem(level,player,topGrillHit(pos,2)).consumesAction(),"farm top grill: native sneak interaction withdraws an unfinished input");
            check(inventoryCount(player,raw)==1&&profile.save().equals(beforeRaw),"farm top grill: early withdrawal restores exact raw components and creates no cooking credit");
            player.setShiftKeyDown(false);player.getInventory().clearContent();
            call(be,"tick",level,pos,be.getBlockState(),be);
            check(((Number)call(be,"getGrillProgress",0)).intValue()==0&&((Number)call(be,"getGrillProgress",1)).intValue()==0,"farm top grill: cold native stove never advances top cooking");
            check(Boolean.TRUE.equals(call(be,"flipGrillItem",0)),"farm top grill: native first flip remains available");
            long flip=((Number)call(be,"getGrillFlipStart",0)).longValue();
            check(!Boolean.TRUE.equals(call(be,"flipGrillItem",0)),"farm top grill: immediate second flip remains rejected");
            clock.setGameTime(flip+39);check(!Boolean.TRUE.equals(call(be,"flipGrillItem",0)),"farm top grill: native flip cooldown still rejects at39 ticks");
            clock.setGameTime(flip+40);check(Boolean.TRUE.equals(call(be,"flipGrillItem",0)),"farm top grill: native flip cooldown admits exactly at40 ticks");
            clock.setGameTime(originalTime);
            var inventory=(net.minecraft.world.Container)be;var innerRecipe=recipe(level,"farm_and_charm:stove/farmers_bread");
            operation(player,be,()->{for(int i=0;i<innerRecipe.getIngredients().size();i++)inventory.setItem(i+1,innerRecipe.getIngredients().get(i).getItems()[0].copyWithCount(1));});
            inventory.setItem(4,new ItemStack(net.minecraft.world.item.Items.COAL,2));
            check(Boolean.TRUE.equals(call(be,"ignite")),"farm top grill: actual native stove ignites from one fuel");
            int burn=((Number)field(be,"burnTime")).intValue();
            com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();call(be,"tick",level,pos,be.getBlockState(),be);
            check(((Number)call(be,"getGrillProgress",0)).intValue()==2&&((Number)call(be,"getGrillProgress",1)).intValue()==2,"farm top grill: independent active slots receive only passive-wait acceleration");
            check(((Number)field(be,"cookTime")).intValue()==2&&((Number)field(be,"burnTime")).intValue()==burn-1,"farm top grill: simultaneous inner recipe keeps separate progress and native one-tick fuel consumption");
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"farm top grill: native grill arrays, item owners and inner inventory survive BE serialization");
            level.setBlockEntity(restored);be=restored;
            check(((Number)call(be,"getGrillProgress",0)).intValue()==2&&((Number)field(be,"cookTime")).intValue()==2,"farm top grill: native reload keeps top and inner timer values independent");
            var progress=(int[])field(be,"grillProgress");var total=(int[])field(be,"grillTotal");
            progress[0]=total[0]-1;set(be,"cookTime",((Number)field(be,"cookTimeTotal")).intValue()-1);
            call(be,"tick",level,pos,be.getBlockState(),be);
            var cooked=(ItemStack)call(be,"getGrillItem",0);
            check(cooked.is(net.minecraft.world.item.Items.COOKED_BEEF)&&Boolean.TRUE.equals(call(be,"isGrillDone",0)),"farm top grill: native recipe completes one real beef serving at the original boundary");
            var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(cooked).getCompound(ProductionTracker.PENDING));
            check(batch.contributors().equals(java.util.Set.of(player.getUUID()))&&batch.method().equals("minecraft:campfire_cooking"),"farm top grill: finished beef belongs only to its actual inserter and native campfire recipe method");
            var inner=ledger(be).peek(0);check(inner!=null&&inner.count()==3&&inner.contributors().equals(java.util.Set.of(player.getUUID())),"farm top grill: top recipe cannot merge its foreign neighbor or inner recipe ledger");
            player.getInventory().clearContent();
            check(level.getBlockState(pos).useWithoutItem(level,player,topGrillHit(pos,0)).consumesAction(),"farm top grill: actual native completed-food interaction delivers to inventory");
            var taken=player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.COOKED_BEEF)).findFirst().orElseThrow();quality(player,taken,"farm top grill");
            check(!com.chi__you.cuisinejournal.data.StackData.read(taken).contains(ProductionTracker.PENDING),"farm top grill: actual accepted delivery clears pending credit");
            var afterClaim=profile.save();
            check(((ItemStack)call(be,"takeFromGrill",0)).isEmpty()&&profile.save().equals(afterClaim),"farm top grill: repeated empty removal cannot grant another reward");
            progress=(int[])field(be,"grillProgress");total=(int[])field(be,"grillTotal");progress[1]=total[1]-1;call(be,"tick",level,pos,be.getBlockState(),be);
            var supplierProfile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(supplier);var supplierBefore=supplierProfile.save();
            supplier.getInventory().clearContent();
            check(level.getBlockState(pos).useWithoutItem(level,supplier,topGrillHit(pos,1)).consumesAction(),"farm top grill: second supplier retrieves their distinct finished slot");
            var second=supplier.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.COOKED_CHICKEN)).findFirst().orElseThrow();quality(supplier,second,"farm top grill second supplier");
            check(profile.save().equals(afterClaim)&&!supplierProfile.save().equals(supplierBefore),"farm top grill: one supplier's claim does not award the neighboring player's profile");
            topGrillInsert(level,player,be,3,raw);var beforeCover=profile.save();
            level.setBlock(pos.above(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);ejected.clear();capturingEjection=true;
            try{call(be,"tick",level,pos,be.getBlockState(),be);}finally{capturingEjection=false;}
            check(ejected.size()==1&&ItemStack.isSameItemSameComponents(ejected.getFirst().getItem(),raw)&&profile.save().equals(beforeCover),"farm top grill: blocking the top ejects exact unfinished food without awarding cooking");
            level.removeBlock(pos.above(),false);
            topGrillInsert(level,player,be,0,beef);progress=(int[])field(be,"grillProgress");total=(int[])field(be,"grillTotal");progress[0]=total[0]-1;call(be,"tick",level,pos,be.getBlockState(),be);
            var beforeFull=profile.save();for(int i=0;i<36;i++)player.getInventory().setItem(i,new ItemStack(net.minecraft.world.item.Items.STONE,64));
            ejected.clear();capturingEjection=true;
            try{check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,topGrillHit(pos,0)).consumesAction(),"farm top grill: native completed-slot interaction handles full inventory");}finally{capturingEjection=false;}
            check(profile.save().equals(beforeFull)&&ejected.size()==1&&ejected.getFirst().getItem().is(net.minecraft.world.item.Items.COOKED_BEEF),"farm top grill: rejected inventory delivery drops one actual serving and grants no early credit");
            var overflow=ejected.getFirst();var overflowStamp=MealStamp.read(overflow.getItem());player.getInventory().clearContent();overflow.setNoPickUpDelay();overflow.playerTouch(player);
            var recovered=player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.COOKED_BEEF)).findFirst().orElseThrow();quality(player,recovered,"farm top grill overflow pickup");
            check(overflowStamp.equals(MealStamp.read(recovered)),"farm top grill: delayed accepted pickup never rerolls quality after a full-inventory drop");
            var afterPickup=profile.save();overflow.playerTouch(player);check(profile.save().equals(afterPickup),"farm top grill: same overflow entity cannot award twice");
            topGrillCapabilities(level,player,be,beef);
            topGrillInsert(level,player,be,0,beef);topGrillInsert(level,supplier,be,1,chicken);progress=(int[])field(be,"grillProgress");total=(int[])field(be,"grillTotal");progress[0]=total[0]-1;call(be,"tick",level,pos,be.getBlockState(),be);
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));ejected.clear();capturingEjection=true;
            try{check(player.gameMode.destroyBlock(pos),"farm top grill: actual native stove destruction exercises original grill drop path");}finally{capturingEjection=false;}
            var completed=ejected.stream().filter(entity->entity.getItem().is(net.minecraft.world.item.Items.COOKED_BEEF)).toList();
            var unfinished=ejected.stream().filter(entity->entity.getItem().is(net.minecraft.world.item.Items.CHICKEN)).toList();
            check(completed.size()==1&&completed.getFirst().getItem().getCount()==1&&unfinished.size()==1&&ItemStack.isSameItemSameComponents(unfinished.getFirst().getItem(),chicken),"farm top grill: native destruction preserves one completed pending product and exact foreign raw input");
            player.getInventory().clearContent();completed.getFirst().setNoPickUpDelay();completed.getFirst().playerTouch(player);
            var brokenPickup=player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.COOKED_BEEF)).findFirst().orElseThrow();quality(player,brokenPickup,"farm top grill broken-device pickup");
        }finally{capturingEjection=false;clock.setGameTime(originalTime);player.setShiftKeyDown(false);supplier.setShiftKeyDown(false);player.containerMenu=player.inventoryMenu;player.getInventory().clearContent();supplier.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos.above(),false);level.removeBlock(pos,false);}
    }
    private void topGrillCapabilities(ServerLevel level,ServerPlayer player,BlockEntity be,ItemStack input)throws Exception {
        var beforeRules=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.rollbackPoint();
        var field=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.class.getDeclaredField("current");field.setAccessible(true);
        var block=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
        var original=com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.get(block);
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);
        try {
            for(var disabled:List.of(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.RIGHT_CLICK_TAKE,com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.DIRECT_DROP)){
                beforeRules.run();
                var capabilities=new java.util.HashSet<>(original.capabilities());capabilities.remove(disabled);
                var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());
                changed.put(block,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(block,true,original.adapter(),original.method(),capabilities,original.recipeTypes(),original.sources()));field.set(null,Map.copyOf(changed));
                player.getInventory().clearContent();topGrillInsert(level,player,be,0,input);
                ((int[])field(be,"grillProgress"))[0]=((int[])field(be,"grillTotal"))[0]-1;call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
                var before=profile.save();
                if(disabled==com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.RIGHT_CLICK_TAKE){
                    check(level.getBlockState(be.getBlockPos()).useWithoutItem(level,player,topGrillHit(be.getBlockPos(),0)).consumesAction(),"farm top grill: disabled manual credit still permits native food collection");
                }else {
                    level.setBlock(be.getBlockPos().above(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);ejected.clear();capturingEjection=true;
                    try{call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);}finally{capturingEjection=false;}
                    check(ejected.size()==1,"farm top grill: disabled direct-drop credit still preserves native one-product ejection");
                    player.getInventory().clearContent();ejected.getFirst().setNoPickUpDelay();ejected.getFirst().playerTouch(player);level.removeBlock(be.getBlockPos().above(),false);
                }
                var output=player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.COOKED_BEEF)).findFirst().orElseThrow();
                check(profile.save().equals(before)&&(MealStamp.read(output)==null||MealStamp.read(output).cookId()==null)
                        &&(!com.chi__you.cuisinejournal.data.StackData.has(output)||!com.chi__you.cuisinejournal.data.StackData.read(output).contains(ProductionTracker.PENDING)),"farm top grill: "+disabled+" disables rewards and pending replay without deleting the native product");
            }
            beforeRules.run();var capabilities=new java.util.HashSet<>(original.capabilities());capabilities.remove(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Capability.TIMED_PROCESSING);
            var changed=new java.util.HashMap<>(com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.all());
            changed.put(block,new com.chi__you.cuisinejournal.tracking.WorkstationDefinitions.Definition(block,true,original.adapter(),original.method(),capabilities,original.recipeTypes(),original.sources()));field.set(null,Map.copyOf(changed));
            topGrillInsert(level,player,be,0,input);call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(((Number)call(be,"getGrillProgress",0)).intValue()==1,"farm top grill: disabling timed capability restores native single-step wait without changing fuel or flips");
            var unfinished=(ItemStack)call(be,"takeFromGrill",0);check(ItemStack.isSameItemSameComponents(unfinished,input),"farm top grill: capability test returns original unfinished input without metadata leaks");
        }finally{beforeRules.run();player.getInventory().clearContent();level.removeBlock(be.getBlockPos().above(),false);capturingEjection=false;}
    }
    private net.minecraft.world.phys.BlockHitResult topGrillHit(BlockPos pos,int slot){return new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(pos.getX()+(slot%2==0?.28:.72),pos.getY()+1,pos.getZ()+(slot<2?.28:.72)),net.minecraft.core.Direction.UP,pos,false);}
    private void topGrillInsert(ServerLevel level,ServerPlayer player,BlockEntity be,int slot,ItemStack source){
        player.setShiftKeyDown(false);player.setItemInHand(InteractionHand.MAIN_HAND,source.copy());
        check(level.getBlockState(be.getBlockPos()).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,topGrillHit(be.getBlockPos(),slot)).consumesAction(),"farm top grill: native block interaction accepts real input for slot "+slot);
        check(player.getMainHandItem().isEmpty(),"farm top grill: native successful insertion consumes exactly one physical input");
    }
    private void farmCharmStove(ServerLevel level,ServerPlayer player,String block)throws Exception {
        var be=station(level,block,45);var previous=player.position();player.setPos(be.getBlockPos().getCenter());
        check(true,"farm stove: exercising actual native device "+block+" with class "+be.getClass().getName());
        try {
            var recipe=recipe(level,"farm_and_charm:stove/farmers_bread");
            var inventory=(net.minecraft.world.Container)be;var inputs=inventory;
            operation(player,be,()->{for(int i=0;i<recipe.getIngredients().size();i++)inputs.setItem(i+1,recipe.getIngredients().get(i).getItems()[0].copyWithCount(1));});
            inventory.setItem(4,new ItemStack(net.minecraft.world.item.Items.COAL,2));inventory.setItem(0,new ItemStack(net.minecraft.world.item.Items.STONE,64));
            com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(((Number)field(be,"cookTime")).intValue()==0&&inventory.getItem(4).getCount()==2,"farm stove: blocked native output starts no cooking and consumes no fuel");
            inventory.setItem(0,ItemStack.EMPTY);
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            int burn=((Number)field(be,"burnTime")).intValue();
            check(burn>0&&inventory.getItem(4).getCount()==1&&((Number)field(be,"cookTime")).intValue()==2,"farm stove: native ignition consumes one coal while only cooking wait accelerates");
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(((Number)field(be,"burnTime")).intValue()==burn-1&&((Number)field(be,"cookTime")).intValue()==4,"farm stove: accelerated cooking still burns exactly one fuel tick per native tick (fuel "+burn+" -> "+field(be,"burnTime")+", wait="+field(be,"cookTime")+")");
            var saved=be.saveWithFullMetadata(level.registryAccess());
            var restored=BlockEntity.loadStatic(be.getBlockPos(),be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"farm stove: native in-progress save/load restores device");
            level.setBlockEntity(restored);be=restored;inventory=(net.minecraft.world.Container)be;
            check(((Number)field(be,"cookTime")).intValue()==4&&((Number)field(be,"burnTime")).intValue()==burn-1,"farm stove: in-progress wait and fuel survive native serialization");
            set(be,"cookTime",((Number)field(be,"cookTimeTotal")).intValue()-1);
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(inventory.getItem(0).getCount()==3&&inventory.getItem(0).is(recipe.getResultItem(level.registryAccess()).getItem()),"farm stove: accelerated wait lands on native equality completion with original three-loaf result");
            var batch=ledger(be).peek(0);
            check(batch!=null&&batch.count()==3&&batch.belongsTo(player.getUUID()),"farm stove: real production records exact three portions and actual input owner");
            check(batch.ingredients().size()==2&&batch.ingredients().stream().noneMatch(identity->identity.startsWith("minecraft:coal|")||identity.startsWith("minecraft:glass_bottle|")),"farm stove: fuel and returned glass bottle are excluded from real consumed ingredient identities");
            // Native remainders occupy ingredient slots; a second physical batch must first retrieve them.
            var refillMenu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",60,player.getInventory(),player);player.containerMenu=refillMenu;var refillInventory=inventory;
            var beforeRefill=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player).save();
            try{
                for(int i=1;i<=3;i++)if(!inventory.getItem(i).isEmpty()){
                    int source=i;var remainder=inventory.getItem(i).copy();var inputSlot=refillMenu.slots.stream().filter(value->value.container==refillInventory&&value.getContainerSlot()==source).findFirst().orElseThrow();
                    refillMenu.clicked(inputSlot.index,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
                    check(ItemStack.isSameItemSameComponents(refillMenu.getCarried(),remainder)&&inventory.getItem(i).isEmpty(),"farm stove: actual native menu retrieves the first batch's returned container before refilling");
                    player.getInventory().add(refillMenu.getCarried());refillMenu.setCarried(ItemStack.EMPTY);
                }
                for(int i=0;i<recipe.getIngredients().size();i++){
                    int source=i+1;var inputSlot=refillMenu.slots.stream().filter(value->value.container==refillInventory&&value.getContainerSlot()==source).findFirst().orElseThrow();
                    refillMenu.setCarried(recipe.getIngredients().get(i).getItems()[0].copyWithCount(1));refillMenu.clicked(inputSlot.index,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
                    check(refillMenu.getCarried().isEmpty(),"farm stove: actual native menu inserts one legal physical ingredient for the second batch");
                }
                check(com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player).save().equals(beforeRefill),"farm stove: container recovery and second input placement grant no premature cooking credit");
            }finally{refillMenu.setCarried(ItemStack.EMPTY);refillMenu.removed(player);player.containerMenu=player.inventoryMenu;}
            set(be,"cookTime",((Number)field(be,"cookTimeTotal")).intValue()-1);
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(inventory.getItem(0).getCount()==6&&ledger(be).peek(0).count()==6,"farm stove: repeated native batches stack without losing pending production quantities; actual="+inventory.getItem(0).save(level.registryAccess())+"; ledger="+ledger(be).peek(0)+"; inputs="+inventory.getItem(1).saveOptional(level.registryAccess())+","+inventory.getItem(2).saveOptional(level.registryAccess())+"; timer="+field(be,"cookTime")+"/"+field(be,"cookTimeTotal"));
            var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",61,player.getInventory(),player);player.containerMenu=menu;
            var container=inventory;var slot=menu.slots.stream().filter(value->value.container==container&&value.getContainerSlot()==0).findFirst().orElseThrow();
            menu.clicked(slot.index,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
            quality(player,menu.getCarried(),"farm stove");
            check(menu.getCarried().getCount()==6&&inventory.getItem(0).isEmpty()&&ledger(be).peek(0)==null,"farm stove: real menu pickup settles exactly six native servings once");
            menu.setCarried(ItemStack.EMPTY);
            check(Boolean.TRUE.equals(call(be,"extinguish")),"farm stove: native manual extinguishing remains available");
            int remainingFuel=inventory.getItem(4).getCount();call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(((Number)field(be,"burnTime")).intValue()==0&&inventory.getItem(4).getCount()==remainingFuel,"farm stove: manual extinguishing is not bypassed by cooking speed");
        }finally{player.containerMenu=player.inventoryMenu;player.setPos(previous);level.removeBlock(be.getBlockPos(),false);}
    }
    private void farmCharmSilo(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"farm_and_charm:silo_wood",48);var pos=be.getBlockPos();var previous=player.position();player.setPos(pos.getCenter());
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var profileBefore=profile.save();
        try {
            level.setBlock(pos.above(),be.getBlockState(),3);var child=level.getBlockEntity(pos.above());
            call(be,"setHeight",2);call(child,"setController",pos);call(be,"preventConnectivityUpdate");call(child,"preventConnectivityUpdate");
            check(((Number)call(be,"getCapacity")).intValue()==2&&call(child,"getControllerBE")==be,"farm silo: native two-block controller owns two real drying slots");
            var food=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("farm_and_charm:tomato")),2);
            player.setItemInHand(InteractionHand.MAIN_HAND,food);
            var childHit=new net.minecraft.world.phys.BlockHitResult(pos.above().getCenter(),net.minecraft.core.Direction.NORTH,pos.above(),false);
            check(level.getBlockState(pos.above()).useItemOn(food,level,player,InteractionHand.MAIN_HAND,childHit).consumesAction(),"farm silo: actual non-controller block interaction accepts native drying ingredients");
            var inventory=(net.minecraft.world.Container)be;
            check(food.isEmpty()&&inventory.getItem(0).getCount()==1&&inventory.getItem(1).getCount()==1,"farm silo: actual child insertion splits exactly two physical tomatoes into controller inputs");
            inventory.setItem(81,new ItemStack(net.minecraft.world.item.Items.STONE,64));inventory.setItem(82,new ItemStack(net.minecraft.world.item.Items.STONE,64));
            com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
            call(be,"tick",level,pos,be.getBlockState(),be);
            var times=(int[])field(be,"times");
            check(times[0]==2&&times[1]==2,"farm silo: only native active drying slots receive passive waiting speed");
            times[0]=198;times[1]=198;call(be,"tick",level,pos,be.getBlockState(),be);call(be,"tick",level,pos,be.getBlockState(),be);
            check(times[0]==200&&times[1]==200&&inventory.getItem(0).getCount()==1&&inventory.getItem(1).getCount()==1,"farm silo: blocked finish preserves ingredients and clamps accelerated waiting to native200 threshold");
            var saved=be.saveWithFullMetadata(level.registryAccess());var restored=BlockEntity.loadStatic(pos,be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"farm silo: native controller save/load restores waiting and real inventory");
            level.setBlockEntity(restored);be=restored;inventory=(net.minecraft.world.Container)be;call(be,"preventConnectivityUpdate");
            check(call(child,"getControllerBE")==be&&((int[])field(be,"times"))[0]==200,"farm silo: child still resolves restored native controller and its blocked timer");
            inventory.setItem(81,ItemStack.EMPTY);
            call(be,"tick",level,pos,be.getBlockState(),be);
            check(inventory.getItem(0).isEmpty()&&inventory.getItem(1).getCount()==1&&inventory.getItem(81).is(net.minecraft.world.item.Items.BONE_MEAL),"farm silo: native drying completes only one slot when exactly one output slot frees");
            var batch=ledger(be).peek(81);
            check(batch!=null&&batch.count()==1&&batch.belongsTo(player.getUUID())&&batch.ingredients().stream().anyMatch(id->id.startsWith("farm_and_charm:tomato|")),"farm silo: controller provenance survives child insertion, blocked waiting and save/load");
            inventory.setItem(82,ItemStack.EMPTY);call(be,"tick",level,pos,be.getBlockState(),be);
            check(inventory.getItem(1).isEmpty()&&inventory.getItem(82).is(net.minecraft.world.item.Items.BONE_MEAL)&&ledger(be).peek(82).belongsTo(player.getUUID()),"farm silo: second real input completes into its separate output without sharing slot counts");
            player.getInventory().clearContent();player.setShiftKeyDown(false);
            var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.NORTH,pos,false);
            check(level.getBlockState(pos).useItemOn(ItemStack.EMPTY,level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"farm silo: actual native empty-hand interaction opens controller for automatic output");
            ejected.clear();capturingEjection=true;try{call(be,"tick",level,pos,be.getBlockState(),be);}finally{capturingEjection=false;}
            check(ejected.stream().mapToInt(entity->entity.getItem().getCount()).sum()==1&&inventory.getItem(81).isEmpty()&&!inventory.getItem(82).isEmpty(),"farm silo: native open tick ejects exactly one completed physical stack");
            for(var entity:ejected){entity.setNoPickUpDelay();entity.playerTouch(player);}
            check(player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.BONE_MEAL)).mapToInt(ItemStack::getCount).sum()==1,"farm silo: actual ejected stack is picked up once with its real item count");
            check(player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.BONE_MEAL)).allMatch(item->item.get(net.minecraft.core.component.DataComponents.FOOD)==null&&MealStamp.read(item)==null),"farm silo: picked-up compost never gains food properties or a dish quality stamp");
            check(profile.save().equals(profileBefore),"farm silo: native compost outputs never become edible dishes or award cooking progression");
            call(be,"open",false);player.getInventory().clearContent();player.setShiftKeyDown(true);player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            var beforeCount=inventory.getItem(82).getCount();
            check(level.getBlockState(pos).useItemOn(ItemStack.EMPTY,level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"farm silo: native sneak retrieval entry is exercised without replacing host behavior");
            int received=player.getInventory().items.stream().filter(item->item.is(net.minecraft.world.item.Items.BONE_MEAL)).mapToInt(ItemStack::getCount).sum();
            check(beforeCount==1&&inventory.getItem(82).isEmpty()&&received==1&&profile.save().equals(profileBefore),"farm silo repair: actual native sneak delivers the one removed physical output without adding food quality or cooking credit");
            var claimed=profile.save();level.getBlockState(pos).useItemOn(ItemStack.EMPTY,level,player,InteractionHand.MAIN_HAND,hit);check(profile.save().equals(claimed)&&inventory.getItem(82).isEmpty(),"farm silo repair: repeated native retrieval cannot recreate cleared output or grant rewards");
            var original=new ItemStack(net.minecraft.world.item.Items.BONE_MEAL,3);original.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Original silo output"));
            new MealStamp(2,true,5,java.util.UUID.randomUUID(),"Original author").write(original);inventory.setItem(82,original.copy());
            for(int slot=0;slot<36;slot++)player.getInventory().setItem(slot,new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,64));player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            var fullOutput=original.copyWithCount(64);inventory.setItem(82,fullOutput.copy());player.getInventory().setItem(1,original.copyWithCount(63));
            ejected.clear();capturingEjection=true;try{level.getBlockState(pos).useItemOn(ItemStack.EMPTY,level,player,InteractionHand.OFF_HAND,hit);}finally{capturingEjection=false;}
            int heldCount=player.getInventory().items.stream().filter(item->ItemStack.isSameItemSameComponents(item,original)).mapToInt(ItemStack::getCount).sum();
            check(inventory.getItem(82).isEmpty()&&heldCount==64&&ejected.size()==1&&ItemStack.isSameItemSameComponents(ejected.getFirst().getItem(),original)&&ejected.getFirst().getItem().getCount()==63,"farm silo repair: real offhand retrieval fills one available merge space and drops the exact remaining63 with complete original components");
            var countAfter=heldCount;level.getBlockState(pos).useItemOn(ItemStack.EMPTY,level,player,InteractionHand.OFF_HAND,hit);check(player.getInventory().items.stream().filter(item->ItemStack.isSameItemSameComponents(item,original)).mapToInt(ItemStack::getCount).sum()==countAfter,"farm silo repair: repeated full-inventory retrieval cannot duplicate dropped output");
        }finally{capturingEjection=false;player.setShiftKeyDown(false);player.getInventory().clearContent();player.setPos(previous);level.removeBlock(pos.above(),false);level.removeBlock(pos,false);}
    }
    private void displayStorage(ServerLevel level,ServerPlayer player)throws Exception {
        var profile=com.chi__you.cuisinejournal.culinary.ProfileManager.get().of(player);var before=profile.save();
        var pos=new BlockPos(90,180,8);var previous=player.position();player.setPos(pos.getCenter());
        var plate=(net.minecraft.world.level.block.Block)((java.util.function.Supplier<?>)Class.forName("com.jkvin114.displaydelight.init.DisplayBlocks").getField("PLATE").get(null)).get();
        var platedBlock=(net.minecraft.world.level.block.Block)callStatic("com.jkvin114.displaydelight.init.BlockAssociations","getPlateBlockFor",net.minecraft.world.item.Items.COOKIE);
        check(plate!=net.minecraft.world.level.block.Blocks.AIR&&platedBlock!=net.minecraft.world.level.block.Blocks.AIR,"display: actual native plate and cookie display mapping exist");
        var low=displayFood(player,1,"First displayed serving");var high=displayFood(player,4,"Last displayed serving");
        try {
            level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
            level.setBlock(pos,plate.defaultBlockState(),3);
            var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);
            displayInsert(level,player,hit,low,InteractionHand.MAIN_HAND);
            displayInsert(level,player,hit,high,InteractionHand.OFF_HAND);
            check(com.chi__you.cuisinejournal.tracking.DisplayFoodStorage.count(level.getBlockState(pos))==2,"display: main/offhand insertions create exactly two native servings");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.IRON_AXE));
            ejected.clear();capturingEjection=true;
            try{check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryTakePlateWithAxe",player,level,hit)),"display: native axe interaction removes plate without removing food");}
            finally{capturingEjection=false;}
            check(ejected.size()==1&&ejected.getFirst().getItem().is(plate.asItem())&&ejected.getFirst().getItem().getComponentsPatch().isEmpty(),"display: axe removal returns only one native empty plate, never a stamped meal");
            check(com.chi__you.cuisinejournal.tracking.DisplayFoodStorage.count(level.getBlockState(pos))==2,"display: axe stripping keeps both physical serving counts");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(plate.asItem()));
            check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryInsertPlate",player,level,hit,InteractionHand.MAIN_HAND)),"display: native plate reinsertion succeeds");
            check(player.getMainHandItem().isEmpty()&&com.chi__you.cuisinejournal.tracking.DisplayFoodStorage.count(level.getBlockState(pos))==2,"display: plate reinsertion consumes only packaging, not either stored serving");
            reloadPlacedVariants(level);
            player.getInventory().clearContent();player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryTakeItemWithBareHand",player,level,hit)),"display: native single retrieval succeeds");
            check(ItemStack.isSameItemSameComponents(player.getMainHandItem(),high),"display: latest serving returns its exact maker, stars, name, food component and sources");
            check(com.chi__you.cuisinejournal.tracking.DisplayFoodStorage.count(level.getBlockState(pos))==1,"display: one native serving remains after one retrieval");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryTakeItemWithBareHand",player,level,hit)),"display: native final retrieval succeeds");
            check(ItemStack.isSameItemSameComponents(player.getMainHandItem(),low)&&level.getBlockState(pos).is(plate),"display: final serving restores first identity and leaves the native empty plate");
            player.getInventory().clearContent();
            displayInsert(level,player,hit,low,InteractionHand.MAIN_HAND);displayInsert(level,player,hit,high,InteractionHand.MAIN_HAND);
            player.getInventory().setItem(10,new ItemStack(net.minecraft.world.item.Items.COOKIE));
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);player.setShiftKeyDown(true);
            check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryTakeItemWithBareHand",player,level,hit)),"display: native sneak take-all uses inventory delivery");
            check(inventoryCount(player,low)==1&&inventoryCount(player,high)==1,"display: whole-plate inventory retrieval separates incompatible serving components");
            check(level.getBlockState(pos).is(plate)&&com.chi__you.cuisinejournal.tracking.PlacedFoodVariants.stored(level,pos).isEmpty(),"display: take-all clears stored servings without removing the native plate");
            player.getInventory().clearContent();player.setShiftKeyDown(false);
            displayInsert(level,player,hit,low,InteractionHand.MAIN_HAND);displayInsert(level,player,hit,high,InteractionHand.MAIN_HAND);
            var dropped=displayBreak(level,player,pos,false);
            check(countStacks(dropped,low)==1&&countStacks(dropped,high)==1,"display: actual native block destruction preserves every differently stamped serving");
            check(dropped.stream().filter(stack->stack.is(plate.asItem())).mapToInt(ItemStack::getCount).sum()==1,"display: actual break returns one ordinary plate with no invented food metadata");
            check(dropped.stream().filter(stack->stack.is(plate.asItem())).allMatch(stack->stack.getComponentsPatch().isEmpty()),"display: plate packaging remains native and unstamped");
            com.chi__you.cuisinejournal.tracking.PlacedDataCleanup.flush();
            level.setBlock(pos,plate.defaultBlockState(),3);player.setShiftKeyDown(false);
            displayInsert(level,player,hit,low,InteractionHand.MAIN_HAND);
            int maximum=((Number)call(platedBlock,"getMaxStackable")).intValue();
            check(maximum>1,"display: actual cookie display supports a multi-serving plate");
            player.setShiftKeyDown(true);displayInsert(level,player,hit,high.copyWithCount(maximum-1),InteractionHand.MAIN_HAND);
            check(com.chi__you.cuisinejournal.tracking.DisplayFoodStorage.count(level.getBlockState(pos))==maximum,"display: native sneak insertion fills the plate to its exact capacity");
            var silkDrops=displayBreak(level,player,pos,true);
            var whole=silkDrops.stream().filter(stack->stack.is(platedBlock.asItem())).findFirst().orElseThrow();
            check(whole.getCount()==1&&whole.get(net.minecraft.core.component.DataComponents.FOOD)==null,"display: silk touch returns one nonedible native decorative block");
            check(com.chi__you.cuisinejournal.data.StackData.read(whole).getList("cuisinejournal:display_contents",10).size()==maximum,"display: silk block stores exactly the native number of physical serving components");
            var restoredWhole=ItemStack.parse(level.registryAccess(),whole.save(level.registryAccess())).orElseThrow();
            com.chi__you.cuisinejournal.tracking.PlacedDataCleanup.flush();player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND,restoredWhole);
            var supportHit=new net.minecraft.world.phys.BlockHitResult(pos.below().getCenter(),net.minecraft.core.Direction.UP,pos.below(),false);
            check(restoredWhole.useOn(new net.minecraft.world.item.context.UseOnContext(player,InteractionHand.MAIN_HAND,supportHit)).consumesAction(),"display: serialized silk block can be placed through actual BlockItem use");
            check(com.chi__you.cuisinejournal.tracking.DisplayFoodStorage.count(level.getBlockState(pos))==maximum,"display: restored decorative block retains native full-plate state");
            player.getInventory().clearContent();player.setShiftKeyDown(true);
            check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryTakeItemWithBareHand",player,level,hit)),"display: restored full plate supports native retrieval");
            check(inventoryCount(player,low)==1&&inventoryCount(player,high)==maximum-1,"display: silk break/save/place/take preserves the ordered mixed-quality physical servings");
            player.getInventory().clearContent();player.setShiftKeyDown(false);
            displayInsert(level,player,hit,low,InteractionHand.MAIN_HAND);displayInsert(level,player,hit,high,InteractionHand.MAIN_HAND);
            for(int i=0;i<36;i++)player.getInventory().setItem(i,new ItemStack(net.minecraft.world.item.Items.STONE,64));
            player.getInventory().setItem(10,new ItemStack(net.minecraft.world.item.Items.COOKIE,64));
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);player.setShiftKeyDown(true);
            ejected.clear();capturingEjection=true;
            try{check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryTakeItemWithBareHand",player,level,hit)),"display: native full-inventory take-all completes");}
            finally{capturingEjection=false;}
            var overflow=ejected.stream().map(entity->entity.getItem().copy()).toList();
            check(inventoryCount(player,low)+countStacks(overflow,low)==1&&inventoryCount(player,high)+countStacks(overflow,high)==1,"display: full inventory conserves both incompatible component servings across inventory and dropped remainder");
            check(!overflow.isEmpty()&&level.getBlockState(pos).is(plate),"display: inventory overflow drops real remainder once and leaves native empty plate");
            player.getInventory().clearContent();player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.STONE));
            check(!Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryPlaceItemOnPlate",player,level,hit,true)),"display: rejected native insertion stays rejected");
            check(player.getMainHandItem().is(net.minecraft.world.item.Items.STONE)&&player.getMainHandItem().getCount()==1&&com.chi__you.cuisinejournal.tracking.PlacedFoodVariants.stored(level,pos).isEmpty(),"display: failed insertion consumes nothing and leaves no stored food identity");
            displaySmallAndWorld(level,player,pos);
            check(profile.save().equals(before),"display: storage, both retrievals and both break paths never award cooking XP, counts or progression");
        } finally {
            capturingEjection=false;player.setShiftKeyDown(false);player.getInventory().clearContent();player.setPos(previous);
            level.removeBlock(pos,false);level.removeBlock(pos.below(),false);com.chi__you.cuisinejournal.tracking.PlacedDataCleanup.flush();
        }
    }
    private void displaySmallAndWorld(ServerLevel level,ServerPlayer player,BlockPos pos)throws Exception {
        var smallPlate=(net.minecraft.world.level.block.Block)((java.util.function.Supplier<?>)Class.forName("com.jkvin114.displaydelight.init.DisplayBlocks").getField("SMALL_PLATE").get(null)).get();
        level.setBlock(pos,smallPlate.defaultBlockState(),3);
        var small=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("farmersdelight:cake_slice")));
        new MealStamp(2,false,5,player.getUUID(),"Small plate cook").write(small);
        small.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Original cake slice"));
        var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);
        player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,small.copy());
        check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryPlaceItemOnSmallPlate",player,level,hit,true)),"display: actual small-plate insertion succeeds");
        check(player.getMainHandItem().isEmpty()&&com.chi__you.cuisinejournal.tracking.DisplayFoodStorage.count(level.getBlockState(pos))==1,"display: small plate holds exactly its one consumed serving");
        check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryTakeItemWithBareHand",player,level,hit)),"display: actual small-plate retrieval succeeds");
        check(ItemStack.isSameItemSameComponents(small,player.getMainHandItem())&&level.getBlockState(pos).is(smallPlate),"display: small plate returns exact original food and native empty small plate");
        check(new ItemStack(smallPlate.asItem()).get(net.minecraft.core.component.DataComponents.FOOD)==null,"display: decorative small plate never gains an edible component");
        level.removeBlock(pos,false);com.chi__you.cuisinejournal.tracking.PlacedDataCleanup.flush();
        var rice=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("farmersdelight:cooked_rice")));
        new MealStamp(3,true,5,player.getUUID(),"Bowl cook").write(rice);
        rice.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Stored original rice"));
        player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,rice.copy());player.setShiftKeyDown(true);
        var supportHit=new net.minecraft.world.phys.BlockHitResult(pos.below().getCenter(),net.minecraft.core.Direction.UP,pos.below(),false);
        check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryPlaceItem",player,level,supportHit,true)),"display: actual native direct-world food placement succeeds");
        check(player.getMainHandItem().isEmpty()&&com.chi__you.cuisinejournal.tracking.DisplayFoodStorage.supports(level.getBlockState(pos)),"display: world placement consumes one food and creates native decorative state");
        check(ItemStack.isSameItemSameComponents(rice,com.chi__you.cuisinejournal.tracking.PlacedFoodVariants.stored(level,pos)),"display: actual placed original food records one complete source stack");
        var drops=displayBreak(level,player,pos,false);
        check(countStacks(drops,rice)==1,"display: native destruction of directly placed food returns exact original rice components");
        player.setShiftKeyDown(false);
    }
    private ItemStack displayFood(ServerPlayer player,int stars,String name){
        var result=new ItemStack(net.minecraft.world.item.Items.COOKIE);
        new MealStamp(stars,stars==4,5,stars==4?new java.util.UUID(0,704):player.getUUID(),"Display cook "+stars).write(result);
        result.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal(name));
        result.set(net.minecraft.core.component.DataComponents.FOOD,new net.minecraft.world.food.FoodProperties.Builder().nutrition(stars+4).saturationModifier(.3F).build());
        IngredientProvenance.sources(result,List.of(new ItemStack(stars==1?net.minecraft.world.item.Items.APPLE:net.minecraft.world.item.Items.CARROT)));
        return result;
    }
    private void displayInsert(ServerLevel level,ServerPlayer player,net.minecraft.world.phys.BlockHitResult hit,ItemStack food,InteractionHand hand)throws Exception {
        player.setItemInHand(hand,food.copy());
        check(Boolean.TRUE.equals(callStatic("com.jkvin114.displaydelight.events.InterationManager","tryPlaceItemOnPlate",player,level,hit,hand==InteractionHand.MAIN_HAND)),"display: actual host accepts serving insertion");
        check(player.getItemInHand(hand).isEmpty(),"display: native insertion consumes the supplied physical serving count");
    }
    private List<ItemStack> displayBreak(ServerLevel level,ServerPlayer player,BlockPos pos,boolean silk){
        var tool=new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
        if(silk)tool.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH),1);
        player.setItemInHand(InteractionHand.MAIN_HAND,tool);ejected.clear();capturingEjection=true;
        try {check(player.gameMode.destroyBlock(pos),"display: actual server player breaks the native decorative block");}
        finally {capturingEjection=false;}
        return ejected.stream().map(entity->entity.getItem().copy()).toList();
    }
    private static int inventoryCount(ServerPlayer player,ItemStack template){
        int count=0;for(int i=0;i<player.getInventory().getContainerSize();i++){var stack=player.getInventory().getItem(i);if(ItemStack.isSameItemSameComponents(stack,template))count+=stack.getCount();}return count;
    }
    private static int countStacks(List<ItemStack> stacks,ItemStack template){return stacks.stream().filter(stack->ItemStack.isSameItemSameComponents(stack,template)).mapToInt(ItemStack::getCount).sum();}
    private void reloadPlacedVariants(ServerLevel level)throws Exception {
        var get=com.chi__you.cuisinejournal.tracking.PlacedFoodVariants.class.getDeclaredMethod("get",ServerLevel.class);get.setAccessible(true);
        var data=(com.chi__you.cuisinejournal.tracking.PlacedFoodVariants)get.invoke(null,level);
        var saved=data.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess());
        var load=com.chi__you.cuisinejournal.tracking.PlacedFoodVariants.class.getDeclaredMethod("load",net.minecraft.nbt.CompoundTag.class,net.minecraft.core.HolderLookup.Provider.class);load.setAccessible(true);
        var restored=(com.chi__you.cuisinejournal.tracking.PlacedFoodVariants)load.invoke(null,saved,level.registryAccess());
        level.getDataStorage().set("cuisinejournal_placed_food_variants",restored);
        check(restored.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()).equals(saved),"display: real registry-aware SavedData encode/decode preserves full serving components (not a server restart)");
    }
    private void vineryProduction(ServerLevel level,ServerPlayer player)throws Exception {
        applePress(level,player);
        vineryBarrel(level,player);
    }
    private void applePress(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"vinery:apple_press",35);
        var previousPosition=player.position();player.setPos(be.getBlockPos().getCenter());
        try {
            var inventory=(net.minecraft.world.Container)be;
            var initialInventory=inventory;
            operation(player,be,()->initialInventory.setItem(0,new ItemStack(net.minecraft.world.item.Items.APPLE,2)));
            inventory.setItem(3,new ItemStack(net.minecraft.world.item.Items.STONE,64));
            int mashDuration=((Number)field(be,"maxProgress1")).intValue();
            int fermentDuration=((Number)field(be,"maxProgress2")).intValue();
            com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(((Number)field(be,"progress1")).intValue()==2,"vinery apple press: successful passive mashing uses cooking speed");
            set(be,"progress1",mashDuration-1);
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(inventory.getItem(0).getCount()==1&&inventory.getItem(1).is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("vinery:apple_mash"))),"vinery apple press: real mashing consumes one apple and produces the intermediate");
            var batch=ledger(be).peek(1);
            check(batch!=null&&batch.belongsTo(player.getUUID())&&batch.ingredients().stream().anyMatch(id->id.startsWith("minecraft:apple|")),"vinery apple press: intermediate remembers the actual apple inserter");
            set(be,"progress1",mashDuration-1);
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(inventory.getItem(0).isEmpty()&&inventory.getItem(1).getCount()==2&&ledger(be).peek(1).count()==2,"vinery apple press: journal sources do not block repeated native intermediate stacking");
            var fits=be.getClass().getDeclaredMethod("fits",ItemStack.class,ItemStack.class);fits.setAccessible(true);
            var nativeResult=recipe(level,"vinery:apple_mashing/apple_mash").getResultItem(level.registryAccess());
            var named=nativeResult.copy();named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Native named mash"));
            check(!Boolean.TRUE.equals(fits.invoke(null,named,nativeResult)),"vinery apple press: genuine native component differences still reject stacking");
            check(!Boolean.TRUE.equals(fits.invoke(null,inventory.getItem(1).copyWithCount(64),nativeResult)),"vinery apple press: ignoring journal metadata never bypasses native stack capacity");
            var saved=be.saveWithFullMetadata(level.registryAccess());
            var restored=BlockEntity.loadStatic(be.getBlockPos(),be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"vinery apple press: native intermediate and production ledger survive save/load");
            level.setBlockEntity(restored);be=restored;inventory=(net.minecraft.world.Container)be;
            inventory.setItem(0,ItemStack.EMPTY);
            inventory.setItem(2,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("vinery:wine_bottle")),2));
            set(be,"progress2",fermentDuration-1);
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(inventory.getItem(1).getCount()==2&&inventory.getItem(2).getCount()==2&&ledger(be).peek(3)==null,"vinery apple press: blocked final output cannot consume mash or bottles");
            inventory.setItem(3,ItemStack.EMPTY);
            com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(((Number)field(be,"progress2")).intValue()==2,"vinery apple press: fermentation wait accelerates independently after blocking resets it");
            set(be,"progress2",fermentDuration-1);
            call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
            check(inventory.getItem(1).getCount()==1&&inventory.getItem(2).getCount()==1&&inventory.getItem(3).is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("vinery:apple_juice"))),"vinery apple press: native fermenting consumes one intermediate and bottle");
            batch=ledger(be).peek(3);
            check(batch!=null&&batch.belongsTo(player.getUUID()),"vinery apple press: original apple contributor survives automatic stage transfer");
            var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",57,player.getInventory(),player);player.containerMenu=menu;
            var output=menu.slots.stream().filter(slot->slot.container==menu.slots.getFirst().container&&slot.getContainerSlot()==3).findFirst().orElseThrow();
            menu.clicked(output.index,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
            var extracted=menu.getCarried();
            check(extracted.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("vinery:apple_juice")))&&inventory.getItem(3).isEmpty(),"vinery apple press: real menu withdrawal moves exactly the native juice");
            check(extracted.get(net.minecraft.core.component.DataComponents.FOOD)==null&&!CulinaryRegistries.current().isTracked(ResourceLocation.parse("vinery:apple_juice"))&&MealStamp.read(extracted)==null,"vinery apple press: native nonfood cleansing juice is not turned into a star-awarding dish");
            check(IngredientProvenance.sources(extracted)!=null&&IngredientProvenance.sources(extracted).contains("minecraft:apple"),"vinery apple press: withdrawn preparation retains its original apple source");
            operation(player,be,()->{});
            check(ledger(be).peek(3)==null,"vinery apple press: emptied preparation output reconciles without residual batch credit");
            menu.setCarried(ItemStack.EMPTY);
        }finally{level.removeBlock(be.getBlockPos(),false);player.containerMenu=player.inventoryMenu;player.setPos(previousPosition);}
    }
    private void vineryBarrel(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"vinery:fermentation_barrel",36);
        var previousPosition=player.position();player.setPos(be.getBlockPos().getCenter());
        try {
            var recipe=recipe(level,"vinery:wine_fermentation/red_wine");
            var ingredients=com.chi__you.cuisinejournal.recipe.LetsDoRecipes.inputs(recipe);
            check(ingredients.size()==recipe.getIngredients().size()+1,"vinery barrel: native juice type contributes a catalogue ingredient slot");
            var juice=ingredients.getLast().getItems()[0].copyWithCount(1);
            IngredientProvenance.sources(juice,List.of(new ItemStack(net.minecraft.world.item.Items.APPLE)));
            var inventory=(net.minecraft.world.Container)be;
            var initialInventory=inventory;
            operation(player,be,()->initialInventory.setItem(0,juice.copy()));
            var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(new java.util.UUID(0,702),"Juice supplier"));
            call(be,"tick",level,be.getBlockPos(),be);
            int after=((Number)call(be,"getFluidLevel")).intValue();
            check(after>0&&inventory.getItem(0).isEmpty(),"vinery barrel: native tick stores real supplied juice");
            var extra=juice.copy();IngredientProvenance.sources(extra,List.of(new ItemStack(net.minecraft.world.item.Items.CARROT)));
            operation(supplier,be,()->initialInventory.setItem(0,extra));
            call(be,"tick",level,be.getBlockPos(),be);
            check(((Number)call(be,"getFluidLevel")).intValue()>after,"vinery barrel: second actual insertion adds native stored liquid");
            var saved=be.saveWithFullMetadata(level.registryAccess());
            var restored=BlockEntity.loadStatic(be.getBlockPos(),be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"vinery barrel: native liquid and journal source history survive save/load");
            level.setBlockEntity(restored);be=restored;inventory=(net.minecraft.world.Container)be;
            var restoredInventory=inventory;
            operation(supplier,be,()->{for(int i=0;i<recipe.getIngredients().size();i++)restoredInventory.setItem(i+1,recipe.getIngredients().get(i).getItems()[0].copyWithCount(1));});
            int needed=((Number)call(call(recipe,"getJuiceData"),"amount")).intValue();
            check(((Number)call(be,"getFluidLevel")).intValue()>=needed,"vinery barrel: actual supplied juice satisfies native recipe amount");
            inventory.setItem(5,new ItemStack(net.minecraft.world.item.Items.STONE,64));
            set(be,"fermentationTime",com.chi__you.cuisinejournal.tracking.LetsDoSpeed.wineDuration()-1);
            call(be,"tick",level,be.getBlockPos(),be);
            check(((Number)field(be,"fermentationTime")).intValue()==0&&((Number)call(be,"getFluidLevel")).intValue()>=needed,"vinery barrel: blocked native output resets only progress, not stored juice");
            inventory.setItem(5,ItemStack.EMPTY);
            com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
            call(be,"tick",level,be.getBlockPos(),be);
            check(((Number)field(be,"fermentationTime")).intValue()==2,"vinery barrel: successful native fermentation advances only passive waiting");
            int before=((Number)call(be,"getFluidLevel")).intValue();
            set(be,"fermentationTime",com.chi__you.cuisinejournal.tracking.LetsDoSpeed.wineDuration()-1);
            call(be,"tick",level,be.getBlockPos(),be);
            check(!inventory.getItem(5).isEmpty()&&((Number)call(be,"getFluidLevel")).intValue()==before-needed,"vinery barrel: native craft consumes exact configured juice amount");
            var batch=ledger(be).peek(5);
            check(batch!=null&&batch.belongsTo(player.getUUID())&&batch.belongsTo(supplier.getUUID()),"vinery barrel: stored juice suppliers and solid ingredient contributor share the real output");
            check(batch.ingredients().containsAll(java.util.Set.of("minecraft:apple","minecraft:carrot")),"vinery barrel: both distinct upstream sources survive repeated fills and save/load");
            var taken=takeVineryWine(player,be);
            check(IngredientProvenance.sources(taken).containsAll(java.util.Set.of("minecraft:apple","minecraft:carrot")),"vinery barrel: real collected wine retains both stored-juice source histories");
            while(((Number)call(be,"getFluidLevel")).intValue()>needed){
                int storedBefore=((Number)call(be,"getFluidLevel")).intValue();
                completeVineryBatch(level,be,recipe,supplier);
                check(((Number)call(be,"getFluidLevel")).intValue()==storedBefore-needed,"vinery barrel: successive native recipes drain the old liquid by exact configured amounts");
                takeVineryWine(player,be);
            }
            check(((Number)call(be,"getFluidLevel")).intValue()==needed,"vinery barrel: real repeated crafting leaves exactly the last old-juice recipe");
            var freshSupplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(new java.util.UUID(0,703),"Fresh juice supplier"));
            var fresh=juice.copyWithCount(2);IngredientProvenance.sources(fresh,List.of(new ItemStack(net.minecraft.world.item.Items.POTATO)));
            var inputs=inventory;
            operation(supplier,be,()->{
                for(int i=0;i<recipe.getIngredients().size();i++)inputs.setItem(i+1,recipe.getIngredients().get(i).getItems()[0].copyWithCount(1));
                if(inputs.getItem(4).isEmpty())inputs.setItem(4,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("vinery:wine_bottle"))));
            });
            operation(freshSupplier,be,()->inputs.setItem(0,fresh));
            set(be,"fermentationTime",com.chi__you.cuisinejournal.tracking.LetsDoSpeed.wineDuration()-1);
            call(be,"tick",level,be.getBlockPos(),be);
            batch=ledger(be).peek(5);
            check(batch!=null&&batch.belongsTo(player.getUUID())&&batch.belongsTo(supplier.getUUID())&&!batch.belongsTo(freshSupplier.getUUID()),"vinery barrel: old juice depletion credits only old suppliers before same-tick refill");
            var stored=be.getPersistentData().getCompound("cuisinejournal:lets_do_juice");
            var owners=stored.getList("owners",10);
            check(owners.size()==1&&owners.getCompound(0).hasUUID("id")&&owners.getCompound(0).getUUID("id").equals(freshSupplier.getUUID()),"vinery barrel: same-tick fresh refill starts a new contributor history after depletion");
            var sources=stored.getList("sources",8);
            check(sources.contains(net.minecraft.nbt.StringTag.valueOf("minecraft:potato"))&&!sources.contains(net.minecraft.nbt.StringTag.valueOf("minecraft:apple"))&&!sources.contains(net.minecraft.nbt.StringTag.valueOf("minecraft:carrot")),"vinery barrel: empty-and-refill never leaks previous upstream flavor sources");
            takeVineryWine(player,be);
            while(((Number)call(be,"getFluidLevel")).intValue()>=needed){
                int storedBefore=((Number)call(be,"getFluidLevel")).intValue();
                completeVineryBatch(level,be,recipe,freshSupplier);
                check(((Number)call(be,"getFluidLevel")).intValue()==storedBefore-needed,"vinery barrel: new history consumes native juice without a synthetic drain");
                batch=ledger(be).peek(5);
                check(batch!=null&&batch.contributors().equals(java.util.Set.of(freshSupplier.getUUID())),"vinery barrel: subsequent real wine belongs only to the new juice and solid supplier");
                takeVineryWine(freshSupplier,be);
            }
            check(!be.getPersistentData().contains("cuisinejournal:lets_do_juice"),"vinery barrel: draining final juice clears its persisted source history");
        }finally{level.removeBlock(be.getBlockPos(),false);player.setPos(previousPosition);player.containerMenu=player.inventoryMenu;}
    }
    private void completeVineryBatch(ServerLevel level,BlockEntity be,Recipe<?> recipe,ServerPlayer supplier)throws Exception {
        var inputs=(net.minecraft.world.Container)be;
        operation(supplier,be,()->{
            for(int i=0;i<recipe.getIngredients().size();i++)inputs.setItem(i+1,recipe.getIngredients().get(i).getItems()[0].copyWithCount(1));
            if(inputs.getItem(4).isEmpty())inputs.setItem(4,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("vinery:wine_bottle"))));
        });
        set(be,"fermentationTime",com.chi__you.cuisinejournal.tracking.LetsDoSpeed.wineDuration()-1);
        call(be,"tick",level,be.getBlockPos(),be);
    }
    private ItemStack takeVineryWine(ServerPlayer player,BlockEntity be)throws Exception {
        var inventory=(net.minecraft.world.Container)be;var nativeOutput=inventory.getItem(5).copy();
        var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",58,player.getInventory(),player);player.containerMenu=menu;
        var output=menu.slots.stream().filter(slot->slot.container==inventory&&slot.getContainerSlot()==5).findFirst().orElseThrow();
        menu.clicked(output.index,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
        var taken=menu.getCarried().copy();quality(player,taken,"vinery barrel");
        check(com.chi__you.cuisinejournal.food.FoodVariantIdentity.sameProduct(nativeOutput,taken,com.chi__you.cuisinejournal.food.FoodVariantIdentity.PRODUCTION_BOOKKEEPING),"vinery barrel: actual menu claim keeps native wine-year and other host components exact");
        check(inventory.getItem(5).isEmpty()&&ledger(be).peek(5)==null,"vinery barrel: successful actual pickup consumes the buffered batch exactly once");
        menu.setCarried(ItemStack.EMPTY);player.containerMenu=player.inventoryMenu;return taken;
    }
    private void karrotStations(ServerLevel level,ServerPlayer player)throws Exception {
        var originals=List.copyOf(level.getRecipeManager().getRecipes());
        var all=new ArrayList<net.minecraft.world.item.crafting.RecipeHolder<?>>(originals);
        var compressor=karrotFixture(level,"AirCompressorRecipe","{ingredient:[{item:'minecraft:cooked_beef'},{item:'minecraft:potato'},{item:'minecraft:sugar'},{item:'minecraft:carrot'}],craftingtime:4,container:{item:'kitchenkarrot:empty_can'},result:{id:'kitchenkarrot:canned_beef_potato'}}");
        var barrel=karrotFixture(level,"BrewingBarrelRecipe","{result:{id:'kitchenkarrot:cheese_wheel'},content:{recipe:[{item:'minecraft:milk_bucket'},{item:'minecraft:milk_bucket'},{item:'minecraft:milk_bucket'},{item:'minecraft:milk_bucket'},{item:'minecraft:milk_bucket'},{item:'minecraft:milk_bucket'}],craftingtime:4,water_consumption:0}}");
        all.add(new net.minecraft.world.item.crafting.RecipeHolder<>(ResourceLocation.parse("cuisinejournal:port_smoke_compressor"),compressor));
        all.add(new net.minecraft.world.item.crafting.RecipeHolder<>(ResourceLocation.parse("cuisinejournal:port_smoke_barrel"),barrel));
        try {
            level.getRecipeManager().replaceRecipes(all);
            com.chi__you.cuisinejournal.CuisineJournalServer.rebuildCulinaryRegistry();
            check(com.chi__you.cuisinejournal.recipe.FluidRecipeBridge.inputs(compressor).size()==4,"karrot stations: native compressor fixture exposes four real ingredients, not redstone or container");
            check(com.chi__you.cuisinejournal.recipe.FluidRecipeBridge.inputs(barrel).size()==6,"karrot stations: native barrel fixture preserves six repeated milk ingredients");
            check(true,"karrot stations: explicit native-codec fixtures are used; malformed shipped host JSON remains unmodified");
            karrotCompressor(level,player,compressor);
            karrotBarrel(level,player,barrel);
        } finally {
            level.getRecipeManager().replaceRecipes(originals);
            com.chi__you.cuisinejournal.CuisineJournalServer.rebuildCulinaryRegistry();
            player.containerMenu=player.inventoryMenu;player.getInventory().clearContent();
        }
    }
    @SuppressWarnings("unchecked")
    private Recipe<?> karrotFixture(ServerLevel level,String type,String json)throws Exception {
        var codec=(com.mojang.serialization.MapCodec<? extends Recipe<?>>)Class.forName("io.github.tt432.kitchenkarrot.recipes.recipe."+type).getField("CODEC").get(null);
        return codec.codec().parse(level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),com.google.gson.JsonParser.parseString(json)).getOrThrow();
    }
    private void karrotCompressor(ServerLevel level,ServerPlayer player,Recipe<?> recipe)throws Exception {
        var be=station(level,"kitchenkarrot:air_compressor",31);
        try {
            var input=(net.neoforged.neoforge.items.IItemHandlerModifiable)call(be,"getInput1");
            var fuel=(net.neoforged.neoforge.items.IItemHandlerModifiable)call(be,"getInput2");
            var output=(net.neoforged.neoforge.items.IItemHandlerModifiable)call(be,"getOutput");
            var ingredients=com.chi__you.cuisinejournal.recipe.FluidRecipeBridge.inputs(recipe);
            operation(player,be,()->{
                for(int i=0;i<ingredients.size();i++)input.setStackInSlot(i,ingredients.get(i).getItems()[0].copyWithCount(1));
                input.setStackInSlot(4,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("kitchenkarrot:empty_can"))));
                fuel.setStackInSlot(0,new ItemStack(net.minecraft.world.item.Items.REDSTONE));
            });
            output.setStackInSlot(0,new ItemStack(net.minecraft.world.item.Items.STONE,64));
            call(be,"tick");
            check(((Number)call(be,"getEnergy")).intValue()==120&&fuel.getStackInSlot(0).isEmpty(),"karrot compressor: native redstone charge consumes one fuel and retains120 energy");
            check(input.getStackInSlot(0).getCount()==1&&ledger(be).peek(5)==null,"karrot compressor: blocked output cannot consume ingredients or invent a produced batch");
            output.setStackInSlot(0,ItemStack.EMPTY);
            for(int i=0;i<5;i++)call(be,"tick");
            check(!output.getStackInSlot(0).isEmpty(),"karrot compressor: native start/progress/finish produces the fixture result");
            var batch=ledger(be).peek(5);
            check(batch!=null&&batch.belongsTo(player.getUUID())&&batch.count()==output.getStackInSlot(0).getCount(),"karrot compressor: actual completion records exact output quantity and input author");
            check(batch.ingredients().size()==4&&batch.ingredients().stream().noneMatch(identity->identity.startsWith("minecraft:redstone|")||identity.startsWith("kitchenkarrot:empty_can|")),"karrot compressor: energy and retained can never become culinary ingredients");
            check(((Number)call(be,"getEnergy")).intValue()==110&&input.getStackInSlot(4).getCount()==1,"karrot compressor: native ten-energy cost and reusable can remain unchanged");
            for(int i=0;i<4;i++)check(input.getStackInSlot(i).isEmpty(),"karrot compressor: actual ingredient slot consumed once "+i);
            var supplier=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(new java.util.UUID(0,701),"Port supplier"));
            operation(supplier,be,()->{for(int i=0;i<ingredients.size();i++){
                var next=ingredients.get(i).getItems()[0].copyWithCount(1);
                new MealStamp(3,false,5,supplier.getUUID(),"Port supplier").write(next);input.setStackInSlot(i,next);
            }});
            for(int i=0;i<5;i++)call(be,"tick");
            check(output.getStackInSlot(0).getCount()==2,"karrot compressor: second native batch stacks in the output without losing ingredients or product");
            var shared=ledger(be).peek(5);
            check(shared!=null&&shared.count()==2&&shared.belongsTo(player.getUUID())&&shared.belongsTo(supplier.getUUID()),"karrot compressor: varied stamped ingredients retain both native batches and actual contributors");
            karrotTake(player,be,output,5,"compressor");
        }finally{level.removeBlock(be.getBlockPos(),false);}
    }
    private void karrotBarrel(ServerLevel level,ServerPlayer player,Recipe<?> recipe)throws Exception {
        var be=station(level,"kitchenkarrot:brewing_barrel",32);
        try {
            var input=(net.neoforged.neoforge.items.IItemHandlerModifiable)call(be,"getInput");
            var output=(net.neoforged.neoforge.items.IItemHandlerModifiable)call(be,"getResult");
            var tank=(net.neoforged.neoforge.fluids.capability.IFluidHandler)call(be,"getTank");
            var ingredients=com.chi__you.cuisinejournal.recipe.FluidRecipeBridge.inputs(recipe);
            operation(player,be,()->{for(int i=0;i<ingredients.size();i++)input.setStackInSlot(i,ingredients.get(i).getItems()[0].copyWithCount(1));});
            tank.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,1000),net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            output.setStackInSlot(0,new ItemStack(net.minecraft.world.item.Items.STONE,64));
            for(int i=0;i<5;i++)call(be,"tick");
            var blocked=ledger(be).peek(6);
            check(output.getStackInSlot(0).is(net.minecraft.world.item.Items.STONE)&&output.getStackInSlot(0).getCount()==64
                    &&(blocked==null||!blocked.belongsTo(player.getUUID()))&&input.getStackInSlot(0).getCount()==1,"karrot barrel: native blocked finish consumes no milk and awards no false cooking ownership");
            var saved=be.saveWithFullMetadata(level.registryAccess());
            var restored=BlockEntity.loadStatic(be.getBlockPos(),be.getBlockState(),saved,level.registryAccess());
            check(restored!=null,"karrot barrel: native in-progress block entity survives serialized reload");
            level.setBlockEntity(restored);be=restored;
            output=(net.neoforged.neoforge.items.IItemHandlerModifiable)call(be,"getResult");
            output.setStackInSlot(0,ItemStack.EMPTY);
            capturingEjection=true;ejected.clear();
            try{call(be,"tick");}finally{capturingEjection=false;}
            var batch=ledger(be).peek(6);
            check(batch!=null&&batch.belongsTo(player.getUUID()),"karrot barrel: saved input ownership survives reload through native finish");
            check(batch.ingredients().size()==1&&batch.ingredients().iterator().next().startsWith("minecraft:milk_bucket|"),"karrot barrel: real six-slot input collapses to the native milk identity, not returned buckets");
            var resumedTank=(net.neoforged.neoforge.fluids.capability.IFluidHandler)call(be,"getTank");
            check(resumedTank.getFluidInTank(0).getAmount()==1000,"karrot barrel: explicit native zero-water recipe does not drain water");
            check(ejected.size()==6&&ejected.stream().allMatch(entity->entity.getItem().is(net.minecraft.world.item.Items.BUCKET)),"karrot barrel: native six crafting remainders remain six ordinary buckets");
            var resumedInput=(net.neoforged.neoforge.items.IItemHandlerModifiable)call(be,"getInput");
            var resumed=be;
            operation(player,resumed,()->{for(int i=0;i<ingredients.size();i++)resumedInput.setStackInSlot(i,ingredients.get(i).getItems()[0].copyWithCount(1));});
            for(int i=0;i<5;i++)call(be,"tick");
            check(output.getStackInSlot(0).getCount()==2,"karrot barrel: repeated native output stacks despite journal provenance");
            check(ledger(be).peek(6)!=null&&ledger(be).peek(6).count()==2,"karrot barrel: repeated batches retain exact total pending credit");
            karrotTake(player,be,output,6,"barrel");
        }finally{level.removeBlock(be.getBlockPos(),false);}
    }
    private void karrotTake(ServerPlayer player,BlockEntity be,net.neoforged.neoforge.items.IItemHandler output,int ledgerSlot,String name)throws Exception {
        var menu=(net.minecraft.world.inventory.AbstractContainerMenu)call(be,"createMenu",52,player.getInventory(),player);
        player.containerMenu=menu;
        var slot=menu.slots.stream().filter(value->value instanceof net.neoforged.neoforge.items.SlotItemHandler handler&&handler.getItemHandler()==output).findFirst().orElseThrow();
        menu.clicked(slot.index,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
        quality(player,menu.getCarried(),"karrot "+name);
        check(output.getStackInSlot(0).isEmpty()&&ledger(be).peek(ledgerSlot)==null,"karrot "+name+": real menu pickup consumes output and provenance exactly once");
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(slot.index,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
        check(menu.getCarried().isEmpty()&&ledger(be).peek(ledgerSlot)==null,"karrot "+name+": second empty pickup cannot produce another product or claim");
        menu.setCarried(ItemStack.EMPTY);player.containerMenu=player.inventoryMenu;
    }
    private void fruitComponents(ServerLevel level)throws Exception {
        String prefix="dev.xkmc.fruitsdelight.content.recipe.";
        var jamTag=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,ResourceLocation.parse("fruitsdelight:jam"));
        for(String name:List.of("JamCraftShapedRecipe","JamCraftShapelessRecipe")){
            Recipe<?> recipe=level.getRecipeManager().getRecipes().stream().map(net.minecraft.world.item.crafting.RecipeHolder::value)
                    .filter(value->value.getClass().getName().equals(prefix+name)).findFirst().orElse(null);
            if(recipe==null&&name.equals("JamCraftShapedRecipe")){
                var nativeOutput=level.getRecipeManager().getRecipes().stream().map(net.minecraft.world.item.crafting.RecipeHolder::value)
                        .filter(value->value.getClass().getName().equals(prefix+"JamCraftShapelessRecipe")).findFirst().orElseThrow().getResultItem(level.registryAccess());
                var pattern=net.minecraft.world.item.crafting.ShapedRecipePattern.of(Map.of('#',net.minecraft.world.item.crafting.Ingredient.of(BuiltInRegistries.ITEM.get(ResourceLocation.parse("fruitsdelight:apple_jam")))),"#");
                recipe=(Recipe<?>)Class.forName(prefix+name).getConstructor(String.class,net.minecraft.world.item.crafting.ShapedRecipePattern.class,ItemStack.class)
                        .newInstance("port-smoke",pattern,nativeOutput.copy());
                check(true,"fruit: no shaped JSON shipped; explicit native shaped fixture tests the retained component writer");
            }
            if(recipe==null)throw new AssertionError("No native fruit recipe for "+name);
            int width=recipe instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped?shaped.getWidth():3;
            int height=recipe instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped?shaped.getHeight():(recipe.getIngredients().size()+2)/3;
            var inputs=new ArrayList<ItemStack>();var expected=new java.util.TreeSet<String>();
            for(var ingredient:recipe.getIngredients()){
                var options=ingredient.getItems();var input=options.length==0?ItemStack.EMPTY:options[0].copyWithCount(1);inputs.add(input);
                if(!input.isEmpty()&&input.is(jamTag)){
                    Object food=call(input.getItem(),"food");Object fruit=call(food,"fruit");expected.add(((Enum<?>)fruit).name());
                }
            }
            while(inputs.size()<width*height)inputs.add(ItemStack.EMPTY);
            var grid=net.minecraft.world.item.crafting.CraftingInput.of(width,height,inputs);
            check(Boolean.TRUE.equals(call(recipe,"matches",grid,level)),"fruit: actual "+name+" accepts its native ingredient grid");
            var result=(ItemStack)call(recipe,"assemble",grid,level.registryAccess());
            var before=result.copy();
            check(!expected.isEmpty(),"fruit: native "+name+" includes real jam ingredients");
            check(com.chi__you.cuisinejournal.food.FruitJellyFlavorBridge.fruits(result).equals(List.copyOf(expected)),"fruit: "+name+" native component yields exact input-fruit flavors");
            var jams=com.chi__you.cuisinejournal.food.FruitJellyFlavorBridge.jellies(List.copyOf(expected));
            check(jams.size()==expected.size()&&jams.stream().allMatch(BuiltInRegistries.ITEM::containsKey),"fruit: native getJam resolves every stored fruit to an actual item");
            var restored=ItemStack.parse(level.registryAccess(),result.save(level.registryAccess())).orElseThrow();
            check(com.chi__you.cuisinejournal.food.FruitJellyFlavorBridge.fruits(restored).equals(List.copyOf(expected)),"fruit: flavor component survives native save/load");
            check(ItemStack.isSameItemSameComponents(result,before),"fruit: flavor and ingredient queries never modify native components");
        }
        for(String type:List.of("JamBlock","JelloBlock")){
            var block=BuiltInRegistries.BLOCK.stream().filter(value->value.getClass().getName().equals("dev.xkmc.fruitsdelight.content.block."+type)).findFirst().orElseThrow();
            var food=com.chi__you.cuisinejournal.recipe.FruitCauldronBridge.storedFood(block.asItem());
            check(food!=null&&BuiltInRegistries.ITEM.containsKey(food)&&!food.equals(ResourceLocation.withDefaultNamespace("air")),"fruit: actual "+type+" storage resolves to native edible output");
        }
        check(!com.chi__you.cuisinejournal.recipe.FruitCauldronBridge.read().isEmpty(),"fruit: native cauldron interaction table supplies real catalogue recipes");
    }
    private static int namedItems(com.google.gson.JsonElement value,String item){
        if(value.isJsonObject()){
            var object=value.getAsJsonObject();
            int count=object.has("name")&&object.get("name").isJsonPrimitive()&&object.get("name").getAsString().equals(item)?1:0;
            for(var entry:object.entrySet())count+=namedItems(entry.getValue(),item);
            return count;
        }
        if(value.isJsonArray()){int count=0;for(var child:value.getAsJsonArray())count+=namedItems(child,item);return count;}
        return 0;
    }
    private void cheese(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"meadow:cheese_form",0);
        var recipe=recipe(level,"meadow:cheese_form/cheese_wheel");
        var bucket=(net.minecraft.world.item.crafting.Ingredient)call(recipe,"bucket");
        var rennet=(net.minecraft.world.item.crafting.Ingredient)call(recipe,"ingredient");
        for(int i=0;i<4;i++)operation(player,be,()->call(be,"addMilk",bucket.getItems()[0].copy()));
        operation(player,be,()->call(be,"addRennet",rennet.getItems()[0].copy()));
        com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
        set(be,"crank",40);call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
        check(((Number)field(be,"pressTicks")).intValue()>1&&((Number)field(be,"crank")).intValue()==40,"cheese: only passive press time is accelerated");
        check(SharedHostObserver.cheeseTicks>0,"shared host: foreign additive injection and journal speed both remain active");
        int duration=com.chi__you.cuisinejournal.tracking.LetsDoSpeed.cheeseDuration();set(be,"pressTicks",duration-1);
        call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
        check(((Number)field(be,"pressTicks")).intValue()==duration&&((ItemStack)field(be,"result")).isEmpty(),"cheese: waiting completion does not bypass manual release");
        set(be,"crankTicks",6);call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
        check(((Number)field(be,"crank")).intValue()==39&&((Number)field(be,"crankTicks")).intValue()==5,"cheese: native crank step and hold ticks remain unchanged");
        call(be,"finish",level);
        int count=((Number)field(be,"resultCount")).intValue();
        var batch=ledger(be).peek(2);
        check(batch!=null&&batch.count()==count&&batch.belongsTo(player.getUUID()),"cheese: native total and real input author");
        check(batch.ingredients().size()==2,"cheese: milk and rennet only, no invented container input");
        var output=new ArrayList<ItemStack>();
        operation(player,be,()->{for(Object item:(List<?>)call(be,"takeResult"))output.add((ItemStack)item);});
        check(output.stream().mapToInt(ItemStack::getCount).sum()==count,"cheese: native takeResult preserves portions");
        check(ledger(be).peek(2)==null,"cheese: extraction consumes ledger exactly once");
        for(var stack:output)quality(player,stack,"cheese");
        level.removeBlock(be.getBlockPos(),false);
    }
    private void jam(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"bakery:small_cooking_pot",1);
        var recipe=recipe(level,"bakery:jam_cooking/apple_jam");
        for(var ingredient:recipe.getIngredients())operation(player,be,()->{
            check(Boolean.TRUE.equals(call(be,"addIngredient",ingredient.getItems()[0].copy(),player)),"jam: native ingredient accepted");
        });
        check(field(be,"recipeId")!=null,"jam: real recipe resolved");
        com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
        set(be,"timer",158);call(be,"stepCooking",level);
        check(((Number)field(be,"timer")).intValue()==160&&Boolean.TRUE.equals(field(be,"stirDue")),"jam: accelerated wait stops at native stir event");
        int deadline=((Number)field(be,"stirDeadline")).intValue();call(be,"stepCooking",level);
        check(((Number)field(be,"timer")).intValue()==161&&((Number)field(be,"stirDeadline")).intValue()==deadline,"jam: active stir deadline retains real ticks");
        int cookingTime=((Number)field(be,"cookingTime")).intValue();set(be,"stirDue",false);set(be,"timer",cookingTime-1);
        call(be,"stepCooking",level);check(((Number)field(be,"timer")).intValue()==cookingTime,"jam: accelerated wait cannot skip cooking completion");
        call(be,"stepCooking",level);check(((Number)field(be,"timer")).intValue()==cookingTime+1,"jam: perfect window is not accelerated");
        set(be,"timer",cookingTime+499);call(be,"stepCooking",level);
        check(!Boolean.TRUE.equals(field(be,"burnt")),"jam: last native caramel tick retained");
        call(be,"stepCooking",level);check(Boolean.TRUE.equals(field(be,"burnt")),"jam: native burn boundary retained");
        set(be,"burnt",false);set(be,"timer",cookingTime);
        var output=new ArrayList<ItemStack>();
        operation(player,be,()->output.add((ItemStack)call(be,"bottle")));
        check(!output.getFirst().isEmpty(),"jam: native first jar produced");
        int count=1+((Number)field(be,"jarsLeft")).intValue();
        var batch=ledger(be).peek(4);
        check(count>1&&batch!=null&&batch.count()==count-1&&batch.belongsTo(player.getUUID()),"jam: actual consistency portions and author survive first bottle");
        while(Boolean.TRUE.equals(call(be,"canBottle"))&&output.size()<20)
            operation(player,be,()->output.add((ItemStack)call(be,"bottle")));
        check(output.size()==count&&ledger(be).peek(4)==null,"jam: later bottles consume one shared batch without duplication");
        for(var stack:output){
            check(stack.getFoodProperties(player)==null&&MealStamp.read(stack)==null,"jam: native nonfood ingredient is not changed into a dish");
            check(IngredientProvenance.sources(stack)!=null&&!IngredientProvenance.sources(stack).isEmpty(),"jam: actual ingredient sources survive");
        }
        check(output.getFirst().getComponentsPatch().size()>1,"jam: native perfect-jam component survives journal stamp");
        level.removeBlock(be.getBlockPos(),false);
    }
    private void cauldron(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"meadow:cookpot",2);
        Recipe<?> recipe=level.getRecipeManager().getRecipes().stream().map(holder->holder.value())
                .filter(value->ResourceLocation.parse("meadow:cooking").equals(BuiltInRegistries.RECIPE_TYPE.getKey(value.getType())))
                .filter(value->!value.getIngredients().isEmpty()&&value.getIngredients().size()<=4)
                .filter(value->CulinaryRegistries.current().isTracked(CulinaryRegistries.current().productionIdentity(
                        BuiltInRegistries.ITEM.getKey(value.getResultItem(level.registryAccess()).getItem()))))
                .findFirst().orElseThrow();
        for(var ingredient:recipe.getIngredients())operation(player,be,()->{
            var stack=ingredient.getItems()[0].copyWithCount(1);
            call(be,"interact",level,player,InteractionHand.MAIN_HAND,stack);
        });
        @SuppressWarnings("unchecked") var heat=(net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block>)
                Class.forName("net.satisfy.meadow.core.registry.TagRegistry").getField("ALLOWS_COOKING").get(null);
        var heater=BuiltInRegistries.BLOCK.getTag(heat).orElseThrow().iterator().next().value();
        level.setBlock(be.getBlockPos().below(),heater.defaultBlockState(),3);
        var requirement=(java.util.Optional<?>)call(recipe,"getLiquid");
        if(requirement.isPresent()){set(be,"liquid",call(requirement.get(),"id"));set(be,"liquidAmount",4);}
        set(be,"recipe",recipe);set(be,"recipeDirty",false);set(be,"cookTotal",1000);set(be,"foamTimer",80);
        com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
        call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
        check(((Number)field(be,"cookProgress")).intValue()>2&&((Number)field(be,"foamTimer")).intValue()==79,"cauldron: cooking wait accelerates without accelerating foam timer");
        int progress=((Number)field(be,"cookProgress")).intValue();set(be,"foam",true);set(be,"foamSince",level.getGameTime());
        call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
        check(((Number)field(be,"cookProgress")).intValue()==progress+1&&((Number)field(be,"foamTimer")).intValue()==79,"cauldron: active skimming window is not accelerated");
        call(be,"finish",level,recipe);
        var batch=ledger(be).peek(4);
        check(batch!=null&&batch.belongsTo(player.getUUID()),"cauldron: native finish uses new input/output slots");
        check(Boolean.TRUE.equals(call(be,"resultFits",recipe)),"cauldron: ledger metadata does not prevent the next native batch stacking");
        player.getInventory().clearContent();
        var container=(ItemStack)call(recipe,"getContainer");
        operation(player,be,()->call(be,"interact",level,player,InteractionHand.MAIN_HAND,container.copyWithCount(1)));
        var result=player.getInventory().items.stream().filter(stack->!stack.isEmpty()).findFirst().orElseThrow();
        quality(player,result,"cauldron");
        check(ledger(be).peek(4)==null||ledger(be).peek(4).count()==batch.count()-result.getCount(),"cauldron: successful serving consumes only returned amount");
        level.removeBlock(be.getBlockPos(),false);
        level.removeBlock(be.getBlockPos().below(),false);
    }
    private void quality(ServerPlayer player,ItemStack stack,String host){
        var stamp=MealStamp.read(stack);
        var item=BuiltInRegistries.ITEM.getKey(stack.getItem());
        check(stamp!=null&&player.getUUID().equals(stamp.cookId()),host+": actual extraction is stamped with producing player ("+item+", stamp="+stamp+")");
        check(IngredientProvenance.sources(stack)!=null&&!IngredientProvenance.sources(stack).isEmpty(),host+": actual ingredient sources survive");
    }
    private void candlelight(ServerLevel level,ServerPlayer player,String block,String method,int offset)throws Exception {
        var be=station(level,block,offset);
        var previousPosition=player.position();player.setPos(be.getBlockPos().getCenter());
        var recipe=level.getRecipeManager().getRecipes().stream().map(holder->holder.value())
                .filter(value->ResourceLocation.parse(method).equals(BuiltInRegistries.RECIPE_TYPE.getKey(value.getType())))
                .filter(value->!value.getIngredients().isEmpty()&&value.getIngredients().size()<=6)
                .filter(value->CulinaryRegistries.current().isTracked(CulinaryRegistries.current().productionIdentity(
                        BuiltInRegistries.ITEM.getKey(value.getResultItem(level.registryAccess()).getItem()))))
                .findFirst().orElseThrow();
        var inventory=(net.minecraft.world.Container)be;
        operation(player,be,()->{
            for(int i=0;i<recipe.getIngredients().size();i++)inventory.setItem(i,recipe.getIngredients().get(i).getItems()[0].copyWithCount(1));
            Object container=call(recipe,method.endsWith("roaster")?"getContainer":"getContainerItem");
            if(container instanceof ItemStack stack)inventory.setItem(6,stack.copy());
        });
        @SuppressWarnings("unchecked") var heat=(net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block>)
                Class.forName("net.satisfy.farm_and_charm.core.registry.TagRegistry").getField("ALLOWS_COOKING").get(null);
        var heater=BuiltInRegistries.BLOCK.getTag(heat).orElseThrow().iterator().next().value();
        level.setBlock(be.getBlockPos().below(),heater.defaultBlockState(),3);
        String progressField=method.endsWith("roaster")?"roastingTime":"cookingTime";
        com.chi__you.cuisinejournal.tracking.LetsDoSpeed.clear();
        call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
        check(((Number)field(be,progressField)).intValue()==2,block+": inherited parent tick accelerates once, not twice, without registering obsolete child hook");
        set(be,progressField,899);call(be,"tick",level,be.getBlockPos(),be.getBlockState(),be);
        var batch=ledger(be).peek(7);
        check(batch!=null&&batch.belongsTo(player.getUUID()),block+": inherited parent craft records actual producing player");
        var result=inventory.getItem(7).copy();
        check(!result.isEmpty()&&batch.count()==result.getCount(),block+": native extra-output rules retain exact portions");
        check(Boolean.TRUE.equals(call(be,"canCraft",recipe,level.registryAccess()))||inventory.getItem(0).isEmpty(),block+": native completion path retained");
        operation(player,be,()->ProductionTracker.takeDirect(be,result,7));
        quality(player,result,block);
        level.removeBlock(be.getBlockPos(),false);
        level.removeBlock(be.getBlockPos().below(),false);player.setPos(previousPosition);
    }
    private void youkaiKettle(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"youkaishomecoming:kettle",5);
        var recipe=recipe(level,"youkaishomecoming:kettle/black_tea");
        var inventory=(net.minecraft.world.Container)field(be,"items");
        var tank=com.chi__you.cuisinejournal.tracking.FluidProductionTracker.tank(be);
        check(tank!=null,"youkai kettle: native fluid handler discovered");
        operation(player,be,()->{
            var inputs=com.chi__you.cuisinejournal.recipe.FluidRecipeBridge.inputs(recipe);
            check(!inputs.isEmpty(),"youkai kettle: actual recipe exposes ingredients");
            check(inputs.size()==4,"youkai kettle: all four repeated tea leaf slots retained");
            for(int i=0;i<inputs.size();i++)inventory.setItem(i,inputs.get(i).getItems()[0].copyWithCount(1));
            tank.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,1000),net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        });
        set(be,"heat",1000);
        com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,be.getBlockPos(),com.chi__you.cuisinejournal.recipe.CookingMethod.of("youkaishomecoming","kettle"),null);
        call(be,"tick");
        check(((Number)field(be,"recipeProgress")).intValue()>1&&tank.getFluidInTank(0).getAmount()==1000
                &&((Number)field(be,"heat")).intValue()==1000,"youkai kettle: only valid recipe wait accelerates, not heat or water (progress="
                +field(be,"recipeProgress")+",total="+field(be,"totalTime")+",fluid="+tank.getFluidInTank(0)+",heat="+field(be,"heat")+")");
        call(be,"finishRecipe",recipe);
        var data=ProductionLedger.load(be.getPersistentData().getCompound("cuisinejournal:fluid_production"));
        var batch=data.peek(10000);
        check(batch!=null&&batch.belongsTo(player.getUUID())&&batch.count()==tank.getFluidInTank(0).getAmount(),"youkai kettle: real fluid production retains maker and millibuckets");
        var result=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("youkaishomecoming:black_tea")));
        operation(player,be,()->{
            tank.drain(250,net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            com.chi__you.cuisinejournal.tracking.FluidProductionTracker.claimReturned(result);
        });
        quality(player,result,"youkai kettle");
        check(ProductionLedger.load(be.getPersistentData().getCompound("cuisinejournal:fluid_production")).peek(10000).count()==batch.count()-250,
                "youkai kettle: one filled item consumes exactly its fluid amount");
        level.removeBlock(be.getBlockPos(),false);
    }
    private void youkaiSteamer(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"youkaishomecoming:steamer_pot",6);
        var rack=Class.forName("dev.xkmc.youkaishomecoming.content.pot.steamer.RackData").getConstructor().newInstance();
        @SuppressWarnings("unchecked") var racks=(List<Object>)field(be,"racks");racks.add(rack);
        var holder=level.getRecipeManager().getRecipes().stream()
                .filter(row->ResourceLocation.parse("youkaishomecoming:steaming").equals(BuiltInRegistries.RECIPE_TYPE.getKey(row.value().getType())))
                .filter(row->CulinaryRegistries.current().isTracked(BuiltInRegistries.ITEM.getKey(row.value().getResultItem(level.registryAccess()).getItem())))
                .findFirst().orElseThrow();
        var input=holder.value().getIngredients().getFirst().getItems()[0].copyWithCount(1);
        operation(player,be,()->check(Boolean.TRUE.equals(call(rack,"tryAddItemAt",be,level,input,0,player)),"youkai steamer: native player insertion accepted"));
        var item=((Object[])field(rack,"list"))[0];
        call(item,"tick",be,level,0D);
        int total=((Number)call(holder.value(),"getCookingTime")).intValue();
        set(item,"progress",(double)total-1);call(item,"tick",be,level,1D);
        var batch=ProductionLedger.load(be.getPersistentData().getCompound("cuisinejournal:rack_production")).peek(0);
        check(batch!=null&&batch.belongsTo(player.getUUID()),"youkai steamer: native replacement retains input author");
        player.getInventory().clearContent();
        operation(player,be,()->call(rack,"tryTakeItemAt",be,level,0,player,InteractionHand.MAIN_HAND));
        var result=player.getInventory().items.stream().filter(stack->!stack.isEmpty()).findFirst().orElseThrow();
        quality(player,result,"youkai steamer");
        check(ProductionLedger.load(be.getPersistentData().getCompound("cuisinejournal:rack_production")).peek(0)==null,"youkai steamer: successful take cannot claim twice");
        level.removeBlock(be.getBlockPos(),false);
    }
    private void youkaiFermentation(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"youkaishomecoming:fermentation_tank",7);
        var recipe=recipe(level,"youkaishomecoming:simple_fermentation/kappa_village");
        var inventory=(net.minecraft.world.Container)field(be,"items");
        var tank=com.chi__you.cuisinejournal.tracking.FluidProductionTracker.tank(be);
        var capability=level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,be.getBlockPos(),(net.minecraft.core.Direction)null);
        check(capability!=null,"youkai fermentation: real NeoForge capability returns a fluid tank");
        operation(player,be,()->{
            var inputs=com.chi__you.cuisinejournal.recipe.FluidRecipeBridge.inputs(recipe);
            check(inputs.size()==5,"youkai fermentation: repeated rice occupies all five real input slots");
            for(int i=0;i<inputs.size();i++)inventory.setItem(i,inputs.get(i).getItems()[0].copyWithCount(1));
            capability.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,1000),net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        });
        var open=(net.minecraft.world.level.block.state.properties.BooleanProperty)be.getBlockState().getBlock().getStateDefinition().getProperty("open");
        level.setBlock(be.getBlockPos(),be.getBlockState().setValue(open,false),3);
        com.chi__you.cuisinejournal.progression.CookingSpeed.tick(player,be.getBlockPos(),com.chi__you.cuisinejournal.recipe.CookingMethod.of("youkaishomecoming","fermentation"),null);
        call(be,"tick");
        check(((Number)field(be,"totalTime")).intValue()>0,"youkai fermentation: actual filled inputs resolve native recipe (items="
                +java.util.stream.IntStream.range(0,inventory.getContainerSize()).mapToObj(inventory::getItem).toList()+", fluid="+tank.getFluidInTank(0)+")");
        check(((Number)field(be,"fermentationProgress")).intValue()>1,"youkai fermentation: valid closed-lid waiting accelerates");
        int before=((Number)field(be,"fermentationProgress")).intValue();
        level.setBlock(be.getBlockPos(),be.getBlockState().setValue(open,true),3);call(be,"tick");
        check(((Number)field(be,"fermentationProgress")).intValue()==before-1,"youkai fermentation: open-lid decay is not accelerated");
        level.setBlock(be.getBlockPos(),be.getBlockState().setValue(open,false),3);
        set(be,"fermentationProgress",((Number)field(be,"totalTime")).intValue()-1);call(be,"tick");
        var data=ProductionLedger.load(be.getPersistentData().getCompound("cuisinejournal:fluid_production"));
        var batch=data.peek(10000);
        check(batch!=null&&batch.belongsTo(player.getUUID())&&batch.count()==1000,"youkai fermentation: in-place assembly records actual fluid batch and author");
        check(BuiltInRegistries.FLUID.getKey(tank.getFluidInTank(0).getFluid()).equals(ResourceLocation.parse("youkaishomecoming:kappa_village")),"youkai fermentation: native output fluid retained");
        level.removeBlock(be.getBlockPos(),false);
    }
    private void kitchenKarrot(ServerLevel level,ServerPlayer player)throws Exception {
        var holder=level.getRecipeManager().byKey(ResourceLocation.parse("kitchenkarrot:cocktails/birch_sap_vodka")).orElseThrow();
        var recipe=holder.value();var result=recipe.getResultItem(level.registryAccess());
        check(!result.isEmpty()&&!com.chi__you.cuisinejournal.data.StackData.has(result),"karrot: native recipe result uses components without legacy custom data");
        var nutrition=com.chi__you.cuisinejournal.food.KitchenKarrotFoodCompat.properties(result,null);
        var content=call(recipe,"getContent");int hunger=((Number)call(content,"hunger")).intValue();
        float saturation=((Number)call(content,"saturation")).floatValue();
        check(nutrition!=null&&nutrition.nutrition()==hunger&&Math.abs(nutrition.saturation()-hunger*saturation*2)<.0001,
                "karrot: component-selected RecipeHolder supplies hunger and floating saturation coefficient");
        Object property=callStatic("io.github.tt432.kitchenkarrot.item.CocktailItem","getCocktail",result);
        var expectedEffects=(List<?>)call(property,"effectStack");
        var effects=com.chi__you.cuisinejournal.food.KitchenKarrotFoodCompat.effects(result);
        check(!effects.isEmpty()&&effects.size()==expectedEffects.size(),"karrot: actual component effect list read without NBT");
        var restored=ItemStack.parse(level.registryAccess(),result.save(level.registryAccess())).orElseThrow();
        var other=recipe(level,"kitchenkarrot:cocktails/black_pearl").getResultItem(level.registryAccess());
        check(com.chi__you.cuisinejournal.food.FoodVariantIdentity.hasVariant(result),"karrot: component-only cocktail triggers an authoritative host query");
        check(!com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(result).equals(
                com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(other)),"karrot: distinct native cocktail components cannot share a tooltip cache key");
        check(com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(result).equals(
                com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(restored)),"karrot: full component variant key survives save/load");
        check(effects.equals(com.chi__you.cuisinejournal.food.KitchenKarrotFoodCompat.effects(restored)),"karrot: native component effects survive full stack serialization");
        var copied=effects.getFirst();set(copied,"duration",1);
        check(com.chi__you.cuisinejournal.food.KitchenKarrotFoodCompat.effects(restored).getFirst().getDuration()>1,"karrot: effect preview does not mutate the native component");
        var tool=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("kitchenkarrot:shaker")));
        player.getInventory().clearContent();player.getInventory().selected=0;player.getInventory().setItem(0,tool);
        var capability=tool.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.ITEM);
        check(capability instanceof net.neoforged.neoforge.items.ItemStackHandler,"karrot: native shaker capability exposes inventory");
        var handler=(net.neoforged.neoforge.items.ItemStackHandler)capability;
        var inputs=com.chi__you.cuisinejournal.recipe.FluidRecipeBridge.inputs(recipe);
        check(inputs.size()==5,"karrot: record content preserves five real ingredients including duplicate bases");
        for(int i=0;i<inputs.size();i++)handler.setStackInSlot(i,inputs.get(i).getItems()[0].copyWithCount(1));
        var saved=new net.minecraft.nbt.CompoundTag();saved.put("inv",handler.serializeNBT(level.registryAccess()));
        com.chi__you.cuisinejournal.data.StackData.replace(tool,saved);
        tool.getItem().finishUsingItem(tool,level,player);
        var authorSnapshot=com.chi__you.cuisinejournal.data.StackData.read(tool).getCompound("cuisinejournal:kitchen_karrot_shaker").copy();
        check(com.chi__you.cuisinejournal.data.StackData.read(tool).contains("cuisinejournal:kitchen_karrot_shaker"),"karrot: only completed shake records producing player and inputs");
        var menuType=Class.forName("io.github.tt432.kitchenkarrot.menu.ShakerMenu");
        var menu=(net.minecraft.world.inventory.AbstractContainerMenu)menuType.getConstructor(int.class,net.minecraft.world.entity.player.Inventory.class).newInstance(51,player.getInventory());
        var live=(net.neoforged.neoforge.items.ItemStackHandler)field(menu,"handler");var produced=live.getStackInSlot(11);
        check(!produced.isEmpty()&&ItemStack.isSameItem(produced,result),"karrot: native menu inserts the real recipe output");
        for(int i=0;i<5;i++)check(live.getStackInSlot(i).isEmpty(),"karrot: actual input slot consumed once: "+i);
        var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(produced).getCompound(ProductionTracker.PENDING));
        check(batch.belongsTo(player.getUUID())&&batch.count()==produced.getCount(),"karrot: disconnected/offline producer keeps pending credit without guessing menu opener (tracked="
                +CulinaryRegistries.current().isTracked(BuiltInRegistries.ITEM.getKey(produced.getItem()))+", batch="+batch+", saved="+authorSnapshot+", out="+produced.getComponentsPatch()+")");
        check(IngredientProvenance.sources(produced)!=null&&!IngredientProvenance.sources(produced).isEmpty(),"karrot: crafted output retains actual ingredient provenance");
        var taken=live.extractItem(11,1,false);ProductionTracker.pickup(player.getInventory(),taken);
        var delivered=player.getInventory().items.stream().filter(item->item.is(result.getItem())).findFirst().orElseThrow();
        quality(player,delivered,"karrot shaker");
        check(!com.chi__you.cuisinejournal.data.StackData.read(delivered).contains(ProductionTracker.PENDING),"karrot: successful delivery consumes pending credit once");
        check(com.chi__you.cuisinejournal.food.KitchenKarrotFoodCompat.effects(delivered).size()==expectedEffects.size(),"karrot: journal stamp does not erase native cocktail effects");
        menu.removed(player);
        var config=com.chi__you.cuisinejournal.config.ConfigManager.server();boolean oldEffects=config.foodEffects.enabled;
        String oldMode=com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.get();
        var drink=result.copy();new MealStamp(3,true,5,player.getUUID(),"Test").write(drink);
        try {
            com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set("vanilla");
            config.foodEffects.enabled=false;player.removeAllEffects();
            player.getFoodData().tick(player);player.getFoodData().setFoodLevel(0);player.getFoodData().setSaturation(0);
            var adjusted=com.chi__you.cuisinejournal.food.CuisineVanillaBonuses.calculate(hunger,saturation,drink);
            drink.finishUsingItem(level,player);
            check(player.getFoodData().getFoodLevel()==adjusted.nutrition(),"karrot: native direct-eat path applies perfect nutrition exactly once in Vanilla mode");
            check(Math.abs(player.getFoodData().getSaturationLevel()-Math.min(adjusted.nutrition(),adjusted.nutrition()*adjusted.saturationModifier()*2))<.0001,
                    "karrot: actual Vanilla saturation matches star-adjusted preview");
            check(player.getActiveEffects().isEmpty(),"karrot: native component effects obey the disabled food-effect switch");
            check(!com.chi__you.cuisinejournal.food.FoodUseContext.active(),"karrot: use context is closed after actual native consumption");
            config.foodEffects.enabled=true;drink=result.copyWithCount(2);drink.finishUsingItem(level,player);
            check(!player.getActiveEffects().isEmpty(),"karrot: enabled native effects still apply normally");
            player.removeAllEffects();drink=result.copyWithCount(1);drink.finishUsingItem(level,player);
            var exactEffects=com.chi__you.cuisinejournal.food.KitchenKarrotFoodCompat.effects(result);
            check(drink.isEmpty()&&!exactEffects.isEmpty()&&exactEffects.stream().allMatch(effect->{var applied=player.getEffect(effect.getEffect());return applied!=null&&applied.getAmplifier()==effect.getAmplifier()&&applied.getDuration()==effect.getDuration();}),"karrot repair: native last bottle consumes once and applies every original effect with exact level and duration");
            player.removeAllEffects();config.foodEffects.enabled=false;result.copyWithCount(1).finishUsingItem(level,player);check(player.getActiveEffects().isEmpty(),"karrot repair: final-bottle source snapshot does not bypass disabled native effects");config.foodEffects.enabled=true;
            com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set("valheim");
            int before=player.getFoodData().getFoodLevel();drink=result.copy();drink.finishUsingItem(level,player);
            check(player.getFoodData().getFoodLevel()==before,"karrot: Valheim suppresses native hunger without changing the host result");
            var state=com.chi__you.cuisinejournal.food.CuisineFoodService.state(player);state.setDrink(null);
            player.setItemInHand(InteractionHand.MAIN_HAND,result.copyWithCount(2));
            player.startUsingItem(InteractionHand.MAIN_HAND);call(player,"completeUsingItem");
            check(state.drink()!=null&&state.drink().stack().is(result.getItem()),"karrot: native completed-use event admits actual component drink to the Valheim slot");
            check(player.getMainHandItem().getCount()==1,"karrot: successful completed-use event consumes exactly one item");
            var rejected=result.copyWithCount(2);rejected.finishUsingItem(level,player);
            check(rejected.getCount()==2,"karrot: unrefreshable Valheim drink is rejected before the native item consumes it");
            check(!com.chi__you.cuisinejournal.food.FoodUseContext.active(),"karrot: early admission rejection leaves no native-use frame");
            state.setDrink(null);
        } finally {
            config.foodEffects.enabled=oldEffects;com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set(oldMode);
            player.removeAllEffects();
        }
    }
    private static Object callStatic(String className,String name,Object... args)throws Exception {
        for(var method:Class.forName(className).getMethods())if(method.getName().equals(name)&&method.getParameterCount()==args.length)
            return method.invoke(null,args);
        throw new NoSuchMethodException(className+"."+name);
    }
    private void wineAndBeer(ServerLevel level,ServerPlayer player)throws Exception {
        String years="net.satisfy.vinery.core.wine.WineYears";
        var wine=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("vinery:red_wine")));
        check(com.chi__you.cuisinejournal.food.LetsDoFood.wine(wine),"vinery: actual native placeable drink recognized");
        callStatic(years,"setWineYear",wine,level);
        @SuppressWarnings("unchecked") var type=(net.minecraft.core.component.DataComponentType<Object>)BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.parse("vinery:wine_year"));
        Object component=wine.get(type);check(component!=null,"vinery: native wine-year component created");
        int days=((Number)call(component,"daysPerYear")).intValue();
        for(int age:new int[]{0,6,12,24,30,66,100}){
            callStatic(years,"setWineAgeDays",wine,level,age*days);
            int nativeLevel=((Number)callStatic(years,"getEffectLevel",wine,level)).intValue();
            check(com.chi__you.cuisinejournal.food.LetsDoFood.stars(wine)==Math.min(5,nativeLevel),"vinery: component-based native level maps to stars at age "+age);
            Object definition=callStatic("net.satisfy.vinery.core.wine.WineEffects","get",wine.getItem());
            var nativeHolder=(net.minecraft.core.Holder<?>)call(definition,"effect");
            int base=((Number)call(definition,"duration")).intValue();
            int duration=((Number)callStatic(years,"getEffectDuration",wine,level,base)).intValue();
            var effects=com.chi__you.cuisinejournal.food.LetsDoFood.effects(wine,true);
            check(effects.size()==1&&effects.getFirst().getEffect().equals(nativeHolder)&&effects.getFirst().getDuration()==duration,
                    "vinery: configurable native wine effect/duration respected at age "+age);
            int baseAmp=((Number)call(definition,"amplifier")).intValue();
            check(effects.getFirst().getAmplifier()==baseAmp+nativeLevel,"vinery: native configured base amplifier retained at age "+age);
            int maximum=((Number)call(wine.get(type),"maxDuration")).intValue();
            check(com.chi__you.cuisinejournal.food.LetsDoFood.winePerfect(wine)==(nativeLevel>=5&&duration>=maximum),
                    "vinery: perfect requires native maximum level and duration, not removed fixed NBT fields");
        }
        var stamp=new MealStamp(1,true,5,player.getUUID(),"Cellar cook");stamp.write(wine);
        var before=wine.copy();
        var restored=ItemStack.parse(level.registryAccess(),wine.save(level.registryAccess())).orElseThrow();
        check(ItemStack.isSameItemSameComponents(wine,restored),"vinery: native year and journal author both survive save/load");
        var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),level.registryAccess());
        try{
            com.chi__you.cuisinejournal.network.PacketStacks.write(buffer,wine);
            var received=com.chi__you.cuisinejournal.network.PacketStacks.read(buffer);
            check(ItemStack.isSameItemSameComponents(wine,received)&&stamp.equals(MealStamp.read(received)),"vinery: component stream replaces old lossy share-tag override without dropping journal fields");
        }finally{buffer.release();}
        var display=com.chi__you.cuisinejournal.food.LetsDoFood.display(wine);
        check(display.stars()==5&&display.perfect()&&display.cookId().equals(player.getUUID()),"vinery: dynamic full-age quality retains the producing player");
        check(ItemStack.isSameItemSameComponents(wine,before),"vinery: querying age/effect/display never mutates native storage data");
        dynamicVariantClock(level,wine,days);
        var nativeEffect=com.chi__you.cuisinejournal.food.LetsDoFood.effects(wine,true).getFirst();
        player.removeAllEffects();wine.copy().finishUsingItem(level,player);
        var applied=player.getEffect(nativeEffect.getEffect());
        check(applied!=null&&applied.getAmplifier()==nativeEffect.getAmplifier()&&applied.getDuration()==nativeEffect.getDuration(),"vinery: actual inherited native consumption applies the same effect as preview");
        player.removeAllEffects();
        var beer=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("brewery:beer_barley")));
        check(com.chi__you.cuisinejournal.food.LetsDoFood.beer(beer),"brewery: actual native beer item recognized");
        check(com.chi__you.cuisinejournal.food.LetsDoFood.beerQuality(beer)==3,"brewery: untagged beer uses native quality three, not the old inferred quality one");
        for(int q=0;q<=4;q++){
            var sample=beer.copy();callStatic("net.satisfy.brewery.core.item.DrinkBlockItem","addQuality",sample,q);
            var expected=(net.minecraft.world.effect.MobEffectInstance)call(sample.getItem(),"calculateEffectForQuality",q);
            check(com.chi__you.cuisinejournal.food.LetsDoFood.stars(sample)==new int[]{0,1,2,3,5}[q],"brewery mapping: native quality "+q+" follows user-approved 0/1/2/3/5 stars");
            var effects=com.chi__you.cuisinejournal.food.LetsDoFood.effects(sample,true);
            check(effects.size()==1&&effects.getFirst().equals(expected),"brewery: native quality "+q+" effect is previewed without truncating aged or poor variants");
            if(q==0||q==4){
                com.chi__you.cuisinejournal.food.LetsDoFood.stamp(sample,new MealStamp(3,true,5,player.getUUID(),"Brew cook"),true);
                check(((Number)callStatic("net.satisfy.brewery.core.item.DrinkBlockItem","getQuality",sample)).intValue()==q,
                        "brewery: journal stamping never overwrites native special quality "+q);
            }
        }
    }
    private void dynamicVariantClock(ServerLevel level,ItemStack wine,int daysPerYear)throws Exception {
        long originalTime=level.getGameTime();
        var clock=(net.minecraft.world.level.storage.ServerLevelData)level.getLevelData();
        var aging=wine.copy();
        callStatic("net.satisfy.vinery.core.wine.WineYears","startStorage",aging,level,BlockPos.ZERO);
        var unchanged=aging.copy();
        var hot=new ItemStack(net.minecraft.world.item.Items.COOKED_BEEF);
        com.chi__you.cuisinejournal.data.StackData.put(hot,"HotUntil",net.minecraft.nbt.LongTag.valueOf(originalTime+20));
        var hotUnchanged=hot.copy();
        String wineKey=com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(aging);
        String hotKey=com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(hot);
        int age=com.chi__you.cuisinejournal.food.LetsDoFood.wineAgeYears(aging);
        check(com.chi__you.cuisinejournal.food.FoodVariantIdentity.hasVariant(hot),"dynamic variants: hot vanilla food requests an actual-stack query");
        try {
            clock.setGameTime(originalTime+24000L*daysPerYear);
            check(com.chi__you.cuisinejournal.food.LetsDoFood.wineAgeYears(aging)>age,"vinery: actual stored wine ages as native world time advances");
            check(!wineKey.equals(com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(aging)),"vinery: query identity changes with age even when native components stay unchanged");
            check(!hotKey.equals(com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(hot)),"dynamic variants: expired heat invalidates the query identity without editing the item");
            check(ItemStack.isSameItemSameComponents(aging,unchanged)&&ItemStack.isSameItemSameComponents(hot,hotUnchanged),"dynamic variants: clock-based queries preserve every stored component");
        } finally {clock.setGameTime(originalTime);}
        check(wineKey.equals(com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(aging))&&hotKey.equals(com.chi__you.cuisinejournal.food.FoodVariantIdentity.variant(hot)),"dynamic variants: restoring the clock restores both deterministic identities");
    }
    private void manualLetsDo(ServerLevel level,ServerPlayer player)throws Exception {
        var bowl=station(level,"farm_and_charm:crafting_bowl",8);
        var recipe=level.getRecipeManager().getRecipes().stream().map(holder->holder.value())
                .filter(value->ResourceLocation.parse("farm_and_charm:crafting_bowl").equals(BuiltInRegistries.RECIPE_TYPE.getKey(value.getType())))
                .filter(value->!value.getIngredients().isEmpty()&&value.getIngredients().size()<=4).findFirst().orElseThrow();
        var inventory=(net.minecraft.world.Container)bowl;
        operation(player,bowl,()->{
            for(int i=0;i<recipe.getIngredients().size();i++)inventory.setItem(i,recipe.getIngredients().get(i).getItems()[0].copyWithCount(1));
        });
        set(bowl,"stirred",0F);set(bowl,"whiskSpeed",1.2F);
        call(bowl,"tick",level,bowl.getBlockPos(),bowl.getBlockState(),bowl);
        float stirred=((Number)field(bowl,"stirred")).floatValue();
        check(Math.abs(stirred-1.1625F)<.0001,"manual bowl: real whisk progress is not accelerated by cooking bonuses");
        set(bowl,"stirred",199.9F);set(bowl,"whiskSpeed",1.2F);
        call(bowl,"tick",level,bowl.getBlockPos(),bowl.getBlockState(),bowl);
        var result=inventory.getItem(4);
        check(!result.isEmpty(),"manual bowl: native hand operation finishes real recipe");
        var pending=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(result).getCompound(ProductionTracker.PENDING));
        check(pending.belongsTo(player.getUUID())&&pending.count()==result.getCount(),"manual bowl: pending output records actual ingredient inserter and portions");
        check(IngredientProvenance.sources(result)!=null&&!IngredientProvenance.sources(result).isEmpty(),"manual bowl: actual input identities survive native completion");
        level.removeBlock(bowl.getBlockPos(),false);
        var mincer=station(level,"farm_and_charm:mincer",0);var items=(net.minecraft.world.Container)mincer;
        var chunk=new net.minecraft.world.level.ChunkPos(mincer.getBlockPos());level.setChunkForced(chunk.x,chunk.z,true);
        var mince=level.getRecipeManager().getRecipes().stream().map(holder->holder.value())
                .filter(value->ResourceLocation.parse("farm_and_charm:mincer").equals(BuiltInRegistries.RECIPE_TYPE.getKey(value.getType())))
                .filter(value->!value.getIngredients().isEmpty()).findFirst().orElseThrow();
        var input=mince.getIngredients().getFirst().getItems()[0].copyWithCount(1);
        var stamp=new MealStamp(2,false,5,player.getUUID(),"Original cook");stamp.write(input);
        operation(player,mincer,()->items.setItem(0,input));
        set(mincer,"crankSpeed",.5F);set(mincer,"crankTicks",5);set(mincer,"cranked",18F);
        call(mincer,"tick",level,mincer.getBlockPos(),mincer.getBlockState(),mincer);
        check(((Number)field(mincer,"cranked")).floatValue()==19F&&((Number)field(mincer,"crankTicks")).intValue()==4,"manual mincer: native crank speed and action window remain unchanged");
        call(mincer,"tick",level,mincer.getBlockPos(),mincer.getBlockState(),mincer);
        var product=items.getItem(1).copy();
        check(!product.isEmpty()&&stamp.equals(MealStamp.read(product)),"manual mincer: native processed output inherits existing input quality without reroll");
        var batch=ProductionLedger.readBatch(com.chi__you.cuisinejournal.data.StackData.read(product).getCompound(ProductionTracker.PENDING));
        check(batch.belongsTo(player.getUUID()),"manual mincer: processing keeps actual maker for pending output");
        var bounds=new net.minecraft.world.phys.AABB(mincer.getBlockPos()).inflate(3);
        for(var entity:level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,bounds))entity.discard();
        ejected.clear();capturingEjection=true;
        try{call(mincer,"dropItemsInOutputSlot",level,mincer.getBlockPos(),mincer.getBlockState(),mincer);}
        finally{capturingEjection=false;}
        check(items.getItem(1).isEmpty(),"manual mincer: native ejection clears its actual output slot");
        check(ejected.size()==1&&ItemStack.isSameItemSameComponents(product,ejected.getFirst().getItem()),
                "manual mincer: actual spawn event carries the complete pending, quality and provenance components");
        ejected.forEach(net.minecraft.world.entity.Entity::discard);ejected.clear();
        level.removeBlock(mincer.getBlockPos(),false);level.setChunkForced(chunk.x,chunk.z,false);
    }
    private void stagedFoundationFood(ServerLevel level,ServerPlayer player)throws Exception {
        var item=BuiltInRegistries.ITEM.stream().filter(value->{
            var sample=new ItemStack(value);
            var stages=com.chi__you.cuisinejournal.compat.HostReflection.field(value,"foodStages");
            return com.chi__you.cuisinejournal.food.LetsDoFood.kitchenStage(sample)&&stages instanceof Number number&&number.intValue()>0
                    &&sample.getFoodProperties(player)!=null;
        }).findFirst().orElseThrow();
        var food=new ItemStack(item);var stamp=new MealStamp(2,false,5,player.getUUID(),"Stage cook");stamp.write(food);
        food.set(net.minecraft.core.component.DataComponents.RARITY,net.minecraft.world.item.Rarity.UNCOMMON);
        var base=food.get(net.minecraft.core.component.DataComponents.FOOD);
        var effects=new ArrayList<net.minecraft.world.food.FoodProperties.PossibleEffect>(base.effects());
        effects.add(new net.minecraft.world.food.FoodProperties.PossibleEffect(()->new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,600),1F));
        food.set(net.minecraft.core.component.DataComponents.FOOD,new net.minecraft.world.food.FoodProperties(base.nutrition(),base.saturation(),base.canAlwaysEat(),base.eatSeconds(),base.usingConvertsTo(),effects));
        var original=food.copy();player.getInventory().clearContent();player.getInventory().setItem(0,food);
        player.getFoodData().setFoodLevel(0);food.finishUsingItem(level,player);
        var next=player.getInventory().items.stream().filter(stack->stack.is(item)).findFirst().orElseThrow();
        check(com.chi__you.cuisinejournal.food.LetsDoFood.kitchenStageIndex(next)==1,"foundation staged food: native custom-model component advances exactly one stage");
        check(stamp.equals(MealStamp.read(next)),"foundation staged food: producing player and quality survive the next-bite replacement");
        check(next.get(net.minecraft.core.component.DataComponents.RARITY).equals(original.get(net.minecraft.core.component.DataComponents.RARITY)),"foundation staged food: native non-custom-data overrides survive");
        check(next.get(net.minecraft.core.component.DataComponents.FOOD).effects().stream().anyMatch(effect->effect.effect().getEffect().equals(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED)),
                "foundation staged food: inherited ingredient-effect component survives remaining bites");
        player.removeAllEffects();player.getInventory().clearContent();
    }
    private void fondue(ServerLevel level,ServerPlayer player)throws Exception {
        var pot=station(level,"meadow:fondue_pot",2);var pos=pot.getBlockPos();
        @SuppressWarnings("unchecked") var heat=(net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block>)
                Class.forName("net.satisfy.meadow.core.registry.TagRegistry").getField("ALLOWS_COOKING").get(null);
        level.setBlock(pos.below(),BuiltInRegistries.BLOCK.getTag(heat).orElseThrow().iterator().next().value().defaultBlockState(),3);
        var wheel=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("meadow:cheese_wheel")));
        check(Boolean.TRUE.equals(call(pot,"canAccept",wheel)),"fondue: native wheel accepted in empty pot");
        operation(player,pot,()->call(pot,"insert",wheel));
        call(pot,"stir");call(pot,"tick",level,pos,pot.getBlockState(),pot);
        check(((Number)field(pot,"meltTicks")).intValue()==1&&((Number)field(pot,"stirTicks")).intValue()==5,
                "fondue: manual stirring and melting window stays native despite nearby speed bonus");
        set(pot,"meltTicks",((Number)call(pot,"meltDuration")).intValue()-1);
        call(pot,"tick",level,pos,pot.getBlockState(),pot);
        var portions=(List<?>)call(pot,"getPortions");
        check(portions.size()==4,"fondue: actual wheel creates four separately preserved source portions");
        var saved=pot.saveWithFullMetadata(level.registryAccess());
        var restored=BlockEntity.loadStatic(pos,pot.getBlockState(),saved,level.registryAccess());
        check(restored!=null&&((List<?>)call(restored,"getPortions")).size()==4,"fondue: native serialization preserves all melted portions");
        var storedPortion=(ItemStack)((List<?>)call(restored,"getPortions")).getFirst();
        check(com.chi__you.cuisinejournal.data.StackData.read(storedPortion).getUUID("cuisinejournal:fondue_maker").equals(player.getUUID()),
                "fondue: each stored source portion persists the actual inserter");
        var breadTag=net.minecraft.tags.ItemTags.create(ResourceLocation.parse("meadow:bread"));
        var bread=new ItemStack(BuiltInRegistries.ITEM.getTag(breadTag).orElseThrow().iterator().next().value(),4);
        player.getInventory().clearContent();player.setItemInHand(InteractionHand.MAIN_HAND,bread);
        var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);
        for(int i=0;i<4;i++)operation(player,pot,()->{
            call(pot.getBlockState().getBlock(),"useItemOn",bread,pot.getBlockState(),level,pos,player,InteractionHand.MAIN_HAND,hit);
        });
        var output=player.getInventory().items.stream().filter(stack->BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("meadow:cheese_stick")).toList();
        check(output.stream().mapToInt(ItemStack::getCount).sum()==4&&bread.isEmpty(),"fondue: four native dips consume four bread and no extra servings");
        for(var food:output)quality(player,food,"fondue");
        check(((List<?>)call(pot,"getPortions")).isEmpty(),"fondue: all actual source portions consumed once");
        level.removeBlock(pos,false);level.removeBlock(pos.below(),false);player.getInventory().clearContent();
    }
    private void vanillaProduction(ServerLevel level,ServerPlayer player)throws Exception {
        var pos=new BlockPos(8,180,8);level.setBlock(pos,net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState(),3);
        var previous=player.containerMenu;player.getInventory().clearContent();
        var crafting=new net.minecraft.world.inventory.CraftingMenu(81,player.getInventory(),net.minecraft.world.inventory.ContainerLevelAccess.create(level,pos));
        player.containerMenu=crafting;
        try {
            ProductionTracker.beginMenu(player,crafting);
            try{for(int i=1;i<=3;i++)crafting.getSlot(i).set(new ItemStack(net.minecraft.world.item.Items.WHEAT));}
            finally{ProductionTracker.endOperation(player);}
            check(crafting.getSlot(0).getItem().is(net.minecraft.world.item.Items.BREAD),"vanilla crafting: real recipe manager resolves placed wheat to bread");
            crafting.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
            var output=crafting.getCarried();
            check(output.is(net.minecraft.world.item.Items.BREAD)&&output.getCount()==1,"vanilla crafting: native clicked/tryRemove returns one real result");
            var stamp=MealStamp.read(output);
            check(stamp!=null&&player.getUUID().equals(stamp.cookId()),"vanilla crafting: actual result slot credits and stamps the ingredient inserter");
            check(java.util.stream.IntStream.rangeClosed(1,3).allMatch(i->crafting.getSlot(i).getItem().isEmpty()),"vanilla crafting: taking the stamped result consumes each wheat once");
        } finally {crafting.setCarried(ItemStack.EMPTY);crafting.removed(player);player.containerMenu=previous;level.removeBlock(pos,false);}
        level.setBlock(pos,net.minecraft.world.level.block.Blocks.SMOKER.defaultBlockState(),3);
        var smoker=(net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity)level.getBlockEntity(pos);
        operation(player,smoker,()->{smoker.setItem(0,new ItemStack(net.minecraft.world.item.Items.CHICKEN));smoker.setItem(1,new ItemStack(net.minecraft.world.item.Items.COAL));});
        for(int i=0;i<240&&smoker.getItem(2).isEmpty();i++)
            net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(level,pos,smoker.getBlockState(),smoker);
        check(smoker.getItem(2).is(net.minecraft.world.item.Items.COOKED_CHICKEN),"vanilla smoker: native burn completes its actual recipe");
        var batch=ledger(smoker).peek(2);
        check(batch!=null&&batch.belongsTo(player.getUUID())&&batch.ingredients().stream().anyMatch(input->input.startsWith("minecraft:chicken")),"vanilla smoker: static burn callback receives exact owner and consumed input");
        check(batch.ingredients().stream().noneMatch(input->input.startsWith("minecraft:coal")),"vanilla smoker: fuel does not become a recipe ingredient");
        var menu=new net.minecraft.world.inventory.SmokerMenu(82,player.getInventory(),smoker,new net.minecraft.world.inventory.SimpleContainerData(4));
        player.containerMenu=menu;
        try {
            menu.clicked(2,0,net.minecraft.world.inventory.ClickType.PICKUP,player);var output=menu.getCarried();
            var stamp=MealStamp.read(output);
            check(output.is(net.minecraft.world.item.Items.COOKED_CHICKEN)&&stamp!=null&&player.getUUID().equals(stamp.cookId()),"vanilla smoker: actual menu extraction retains maker and quality");
            check(smoker.getItem(2).isEmpty()&&ledger(smoker).peek(2)==null,"vanilla smoker: successful take consumes output ledger exactly once");
        }finally{menu.setCarried(ItemStack.EMPTY);menu.removed(player);player.containerMenu=previous;level.removeBlock(pos,false);}
    }
    private void ubeBaking(ServerLevel level,ServerPlayer player)throws Exception {
        var be=station(level,"ubesdelight:baking_mat_bamboo",0);
        var recipe=recipe(level,"ubesdelight:baking_mat/ensaymada_raw_from_baking_mat");
        var inputs=recipe.getIngredients();
        var inventory=(net.neoforged.neoforge.items.ItemStackHandler)call(be,"getInventory");
        operation(player,be,()->{
            for(int i=0;i<inputs.size();i++)inventory.setStackInSlot(i,inputs.get(i).getItems()[0].copyWithCount(1));
        });
        var tool=((net.minecraft.world.item.crafting.Ingredient)call(recipe,"getTool")).getItems()[0].copy();
        ejected.clear();capturingEjection=true;
        try {
            operation(player,be,()->check(Boolean.TRUE.equals(call(be,"processItemUsingTool",tool,player)),"ube baking: actual first tool step accepted"));
            check(ejected.stream().noneMatch(entity->com.chi__you.cuisinejournal.data.StackData.has(entity.getItem())
                    &&com.chi__you.cuisinejournal.data.StackData.read(entity.getItem()).contains(ProductionTracker.PENDING)),"ube baking: intermediate containers cannot mint cooking credit");
            var savedBatch=ProductionLedger.readBatch(be.getPersistentData().getCompound("cuisinejournal:ube_baking").getCompound("batch"));
            check(savedBatch.belongsTo(player.getUUID()),"ube baking: synthetic stage retains the actual original ingredient inserter");
            var stages=(List<?>)call(recipe,"getProcessStages");
            check(stages.size()>1&&((Boolean)be.getBlockState().getValue((net.minecraft.world.level.block.state.properties.BooleanProperty)be.getBlockState().getBlock().getStateDefinition().getProperty("processing"))),
                    "ube baking: native processing state remains owned by the host");
            var restored=BlockEntity.loadStatic(be.getBlockPos(),be.getBlockState(),be.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
            check(restored!=null,"ube baking: intermediate native block entity reloads");
            level.setBlockEntity(restored);var active=restored;
            for(int i=0;i<stages.size();i++)operation(player,active,()->check(Boolean.TRUE.equals(call(active,"processItemUsingTool",tool,player)),"ube baking: native subsequent tool step accepted"));
            var results=ejected.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                    .filter(stack->BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("ubesdelight:ensaymada_raw")).toList();
            check(!results.isEmpty(),"ube baking: native rolled final outputs are actually spawned");
            check(results.stream().mapToInt(ItemStack::getCount).sum()>=2&&results.stream().mapToInt(ItemStack::getCount).sum()<=3,"ube baking: native mandatory and chance output counts retained");
            for(var output:results){
                var tag=com.chi__you.cuisinejournal.data.StackData.read(output);
                var batch=tag==null?null:ProductionLedger.readBatch(tag.getCompound(ProductionTracker.PENDING));
                check(batch!=null&&batch.belongsTo(player.getUUID())&&batch.count()==output.getCount(),"ube baking: each rolled output retains the original producing player after saved intermediate stage");
                check(batch.ingredients().stream().noneMatch(input->input.contains("ensaymada_stage")),"ube baking: recipe provenance uses consumed inputs, not fake processing-stage models");
            }
            check(!active.getPersistentData().contains("cuisinejournal:ube_baking"),"ube baking: completion clears the intermediate contribution record once");
        }finally{
            capturingEjection=false;ejected.forEach(net.minecraft.world.entity.Entity::discard);ejected.clear();level.removeBlock(be.getBlockPos(),false);
        }
    }
    private void placedCakes(ServerLevel level,ServerPlayer player)throws Exception {
        String previousMode=com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.get();
        var pos=new BlockPos(10,180,8);
        try {
            for(String name:new String[]{"veggiesdelight:carrot_cake","vanillacookbook:cheesecake"}){
                var block=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(name));
                check(block instanceof net.minecraft.world.level.block.CakeBlock,"placed cake: selected actual host is in CakeBlock inheritance family: "+name);
                level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
                level.setBlock(pos,block.defaultBlockState(),3);var state=level.getBlockState(pos);
                var stamp=new MealStamp(3,true,5,player.getUUID(),"Cake cook");var template=new ItemStack(block.asItem());stamp.write(template);
                com.chi__you.cuisinejournal.food.PlacedFoodConsumption.placed(level,pos,state,template);
                var serving=com.chi__you.cuisinejournal.food.CakeFoodCompat.serving(block);
                var base=serving.getFoodProperties(player);
                var bonuses=com.chi__you.cuisinejournal.config.ConfigManager.server().mastery.bonuses;
                var expected=com.chi__you.cuisinejournal.food.CuisineVanillaBonuses.calculate(base.nutrition(),
                        com.chi__you.cuisinejournal.food.FoodPropertiesAccess.modifier(base),stamp,bonuses.vanillaSaturationMultiplierPerStar,
                        bonuses.vanillaMaxStarSaturation,bonuses.vanillaPerfectNutritionMultiplier);
                com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set("vanilla");
                player.getInventory().clearContent();player.getFoodData().tick(player);player.getFoodData().setFoodLevel(0);player.getFoodData().setSaturation(0);
                var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);
                check(state.useWithoutItem(level,player,hit).consumesAction(),"placed cake: native empty-hand bite succeeds: "+name);
                check(player.getFoodData().getFoodLevel()==expected.nutrition(),"placed cake: actual bite applies perfect nutrition once across component and int/float APIs: "+name);
                check(Math.abs(player.getFoodData().getSaturationLevel()-Math.min(expected.nutrition(),expected.nutrition()*expected.saturationModifier()*2))<.0001,
                        "placed cake: actual bite saturation matches star preview: "+name);
                check(com.chi__you.cuisinejournal.food.DelightPlacedFoods.value(level.getBlockState(pos),"bites")==1,"placed cake: native portion counter advances one: "+name);
                level.removeBlock(pos,false);
                level.setBlock(pos,block.defaultBlockState(),3);state=level.getBlockState(pos);
                com.chi__you.cuisinejournal.food.PlacedFoodConsumption.placed(level,pos,state,template);
                com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set("valheim");
                var foodState=com.chi__you.cuisinejournal.food.CuisineFoodService.state(player);foodState.clear();
                int hunger=player.getFoodData().getFoodLevel();
                check(state.useWithoutItem(level,player,hit).consumesAction(),"placed cake: native bite admits a real Valheim food serving: "+name);
                check(player.getFoodData().getFoodLevel()==hunger,"placed cake: Valheim food suppresses native hunger in both eat signatures: "+name);
                check(foodState.allFoods().size()==1&&stamp.equals(MealStamp.read(foodState.allFoods().getFirst().stack())),"placed cake: active food slot retains placed cook and quality: "+name);
                var before=level.getBlockState(pos);
                check(!before.useWithoutItem(level,player,hit).consumesAction()&&level.getBlockState(pos).equals(before),"placed cake: rejected repeat cannot consume another native bite: "+name);
                foodState.clear();level.removeBlock(pos,false);
                if(name.equals("veggiesdelight:carrot_cake")){
                    level.setBlock(pos,block.defaultBlockState(),3);state=level.getBlockState(pos);
                    com.chi__you.cuisinejournal.food.PlacedFoodConsumption.placed(level,pos,state,template);
                    var knife=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("farmersdelight:iron_knife")));
                    player.setItemInHand(InteractionHand.MAIN_HAND,knife);ejected.clear();capturingEjection=true;
                    try{check(state.useItemOn(knife,level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"placed carrot cake: actual FD knife follows native item phase");}
                    finally{capturingEjection=false;}
                    check(foodState.allFoods().isEmpty(),"placed carrot cake: cutting a slice never eats it or occupies a food slot");
                    check(ejected.size()==1&&BuiltInRegistries.ITEM.getKey(ejected.getFirst().getItem().getItem()).toString().equals("veggiesdelight:carrot_cake_slice"),
                            "placed carrot cake: native knife emits its actual slice item");
                    check(stamp.equals(MealStamp.read(ejected.getFirst().getItem())),"placed carrot cake: native slice drop inherits placed quality without a new roll");
                    ejected.forEach(net.minecraft.world.entity.Entity::discard);ejected.clear();level.removeBlock(pos,false);
                }
            }
        }finally{
            capturingEjection=false;com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set(previousMode);
            com.chi__you.cuisinejournal.food.CuisineFoodService.state(player).clear();player.getInventory().clearContent();
            level.removeBlock(pos,false);level.removeBlock(pos.below(),false);
        }
    }
    private void neapolitanCauldron(ServerLevel level,ServerPlayer player)throws Exception {
        var pos=new BlockPos(10,180,8);String oldMode=com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.get();
        com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set("vanilla");
        try {
            var milk=BuiltInRegistries.ITEM.get(ResourceLocation.parse("neapolitan:milk_bottle"));
            var iceCream=BuiltInRegistries.ITEM.get(ResourceLocation.parse("neapolitan:vanilla_ice_cream"));
            var shake=BuiltInRegistries.ITEM.get(ResourceLocation.parse("neapolitan:vanilla_milkshake"));
            var cauldron=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("neapolitan:vanilla_milkshake_cauldron"));
            var relation=com.chi__you.cuisinejournal.recipe.NeapolitanCauldrons.get(cauldron);
            check(relation!=null&&relation.bottle()==shake&&relation.iceCream()==iceCream,"neapolitan cauldron: relation observed from actual enabled native registration");
            level.setBlock(pos,net.minecraft.world.level.block.Blocks.CAULDRON.defaultBlockState(),3);
            var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.UP,pos,false);
            player.getInventory().clearContent();
            for(int i=0;i<3;i++){
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(milk));
                check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"neapolitan cauldron: native milk insertion consumes its actual bottle");
            }
            check(com.chi__you.cuisinejournal.food.DelightPlacedFoods.value(level.getBlockState(pos),"level")==3,"neapolitan cauldron: three inserted bottles remain three native liquid portions");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(iceCream));
            check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"neapolitan cauldron: native ice-cream interaction mixes milkshake");
            check(level.getBlockState(pos).is(cauldron),"neapolitan cauldron: actual host changes liquid identity");
            var outputs=new ArrayList<ItemStack>();
            for(int i=0;i<3;i++){
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
                check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"neapolitan cauldron: native filled-result withdrawal succeeds");
                outputs.add(player.getMainHandItem().copy());
            }
            check(outputs.stream().allMatch(stack->stack.is(shake)&&MealStamp.read(stack)!=null&&player.getUUID().equals(MealStamp.read(stack).cookId())),
                    "neapolitan cauldron: every successfully filled output receives actual maker quality");
            check(level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.CAULDRON),"neapolitan cauldron: taking three portions empties exactly one native batch");
            var stored=new ItemStack(shake);var stamp=new MealStamp(4,true,5,player.getUUID(),"Stored bottle");stamp.write(stored);
            stored.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Component-preserved milkshake"));
            stored.set(net.minecraft.core.component.DataComponents.FOOD,new net.minecraft.world.food.FoodProperties.Builder().nutrition(9).saturationModifier(.6F).alwaysEdible().build());
            var original=stored.copy();player.setItemInHand(InteractionHand.MAIN_HAND,stored);
            check(level.getBlockState(pos).useItemOn(stored,level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"neapolitan cauldron: already-cooked native bottle can be stored");
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
            check(level.getBlockState(pos).useItemOn(player.getMainHandItem(),level,player,InteractionHand.MAIN_HAND,hit).consumesAction(),"neapolitan cauldron: stored native bottle can be withdrawn");
            check(ItemStack.isSameItemSameComponents(original,player.getMainHandItem()),"neapolitan cauldron: storage returns full original components, name, food properties and stamp without a new roll");
        }finally{
            com.chi__you.cuisinejournal.food.CuisineFoodConfig.FOOD_SYSTEM.set(oldMode);level.removeBlock(pos,false);player.getInventory().clearContent();
        }
    }
    private BlockEntity station(ServerLevel level,String name,int offset){
        var pos=new BlockPos(8+offset*2,180,8);
        var block=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(name));
        if(block==net.minecraft.world.level.block.Blocks.AIR)throw new AssertionError("Missing target station "+name);
        level.setBlock(pos,block.defaultBlockState(),3);
        return java.util.Objects.requireNonNull(level.getBlockEntity(pos));
    }
    private Recipe<?> recipe(ServerLevel level,String id){return level.getRecipeManager().byKey(ResourceLocation.parse(id)).orElseThrow().value();}
    private ProductionLedger ledger(BlockEntity be){return ProductionLedger.load(be.getPersistentData().getCompound("cuisinejournal:production"));}
    @FunctionalInterface private interface Action {void run()throws Exception;}
    private void operation(ServerPlayer player,BlockEntity be,Action action)throws Exception {
        ProductionTracker.beginBlock(player,be.getLevel(),be.getBlockPos());
        try{action.run();}finally{ProductionTracker.endOperation(player);}
    }
    private static Object field(Object target,String name)throws Exception {
        for(Class<?> type=target.getClass();type!=null;type=type.getSuperclass())try{var field=type.getDeclaredField(name);field.setAccessible(true);return field.get(target);}catch(NoSuchFieldException ignored){}
        throw new NoSuchFieldException(name);
    }
    private static void set(Object target,String name,Object value)throws Exception {
        for(Class<?> type=target.getClass();type!=null;type=type.getSuperclass())try{
            var field=type.getDeclaredField(name);field.setAccessible(true);field.set(target,value);return;
        }catch(NoSuchFieldException ignored){}
        throw new NoSuchFieldException(name);
    }
    private static Object call(Object target,String name,Object... args)throws Exception {
        for(Class<?> type=target.getClass();type!=null;type=type.getSuperclass())for(var method:type.getDeclaredMethods()){
            if(!method.getName().equals(name)||method.getParameterCount()!=args.length)continue;
            boolean matches=true;for(int i=0;i<args.length;i++){
                Class<?> parameter=method.getParameterTypes()[i];
                matches&=args[i]==null||parameter.isInstance(args[i])||parameter==int.class&&args[i] instanceof Integer
                        ||parameter==boolean.class&&args[i] instanceof Boolean||parameter==double.class&&args[i] instanceof Double;
            }
            if(!matches)continue;
            try{method.setAccessible(true);return method.invoke(target,args);}catch(InvocationTargetException error){throw new IllegalStateException(name,error.getCause());}
        }
        throw new NoSuchMethodException(target.getClass().getName()+"."+name);
    }
    private void check(boolean value,String label){if(!value)throw new AssertionError(label);checks.add(label);}
}
