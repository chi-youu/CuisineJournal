package com.chi__you.cuisinejournal.runtime;

import com.chi__you.cuisinejournal.culinary.*;
import com.chi__you.cuisinejournal.recipe.*;
import com.chi__you.cuisinejournal.tracking.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real extraction and progression, with no game process or player instance changes. */
public final class ProductionExtractionRuntimeTest {
    @BeforeAll static void bootstrap(){net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();}

    private static class Menu extends AbstractContainerMenu {
        Menu(SmokerBlockEntity station){super(null,0);addSlot(new Slot(station,2,0,0){
            @Override public boolean mayPlace(ItemStack stack){return false;}
        });}
        @Override public boolean stillValid(Player player){return true;}
        @Override public ItemStack quickMoveStack(Player player,int index){throw new AssertionError("unexpected fallback");}
    }

    @Test void normalWholeStackAndPartialPickupCreditEveryAcceptedItem() throws Exception {checkExtraction(false,20,20);checkExtraction(false,20,7);}
    @Test void shiftWholeStackCreditsEveryItem() throws Exception {checkExtraction(true,20,20);}
    @Test void dailyPortionsAccumulateWithoutMultiplyingVarietyAndSurviveDayChanges() {
        var dish=net.minecraft.resources.ResourceLocation.parse("farmersdelight:cabbage_rolls");
        var other=net.minecraft.resources.ResourceLocation.parse("minecraft:bread");
        var daily=new StreakState();
        assertEquals(1,daily.recordDailyMeal(0,dish,3));
        assertEquals(1,daily.recordDailyMeal(0,dish,8));
        assertEquals(11,daily.mealsOn(0));
        var restored=StreakState.load(daily.save());
        assertEquals(11,restored.mealsOn(0));assertEquals(1,restored.uniqueMealsToday());
        assertEquals(2,restored.recordDailyMeal(0,other));assertEquals(12,restored.mealsOn(0));
        assertEquals(0,restored.mealsOn(1));
        restored.recordDailyMeal(1,dish,2);
        assertEquals(2,restored.mealsOn(1));assertEquals(1,restored.uniqueMealsToday());
        restored.recordDailyMeal(1,other,0);restored.recordDailyMeal(1,other,-1);
        assertEquals(2,restored.mealsOn(1));assertEquals(1,restored.uniqueMealsToday());
        restored.recordDailyMeal(1,dish,Integer.MAX_VALUE);assertEquals(Integer.MAX_VALUE,restored.mealsOn(1));
    }
    @Test void potAccumulatesAndTransfersAllTwentyPortions() {
        var pot=new vectorwing.farmersdelight.testing.CookingPotBlockEntity();
        var level=mock(net.minecraft.world.level.Level.class);pot.setLevel(level);
        var inventory=pot.getInventory();var owner=new UUID(0,123);
        inventory.setStackInSlot(0,new ItemStack(Items.CARROT,20));
        var ledger=new ProductionLedger();ledger.syncInput(0,"minecraft:carrot|",20,owner);
        pot.getPersistentData().put("cuisinejournal:production",ledger.save());
        for(int i=0;i<20;i++){
            ProductionTracker.beginCooking(pot);inventory.getStackInSlot(0).shrink(1);
            if(i==0)inventory.setStackInSlot(6,new ItemStack(Items.COOKED_CHICKEN));else inventory.getStackInSlot(6).grow(1);
            ProductionTracker.endCooking(pot);
            ProductionTracker.beginTransfer(pot);
            var serving=inventory.getStackInSlot(6).split(1);
            if(i==0)inventory.setStackInSlot(8,serving);else inventory.getStackInSlot(8).grow(1);
            ProductionTracker.endTransfer(pot);
        }
        var saved=ProductionLedger.load(pot.getPersistentData().getCompound("cuisinejournal:production"));
        assertEquals(20,saved.peek(8).count());assertTrue(saved.peek(8).belongsTo(owner));
        assertEquals(20,saved.take(8,20).getFirst().count());assertTrue(saved.take(8,20).isEmpty());
        ProductionTracker.clear();
    }

    @FunctionalInterface private interface PlayerCheck {
        void run(ServerPlayer player, CulinaryProfile profile, java.lang.reflect.Field registry) throws Exception;
    }

    private void withPlayer(PlayerCheck action) throws Exception {
        var current=CulinaryRegistries.class.getDeclaredField("current");current.setAccessible(true);var previous=current.get(null);
        var profilesField=ProfileManager.class.getDeclaredField("instance");profilesField.setAccessible(true);var previousProfiles=profilesField.get(null);
        var player=mock(ServerPlayer.class);var uuid=new UUID(0,123);when(player.getUUID()).thenReturn(uuid);
        when(player.getGameProfile()).thenReturn(new GameProfile(uuid,"Cook"));
        player.connection=mock(net.minecraft.server.network.ServerGamePacketListenerImpl.class);
        var profile=new CulinaryProfile(uuid);
        var profilesConstructor=ProfileManager.class.getDeclaredConstructor(com.chi__you.cuisinejournal.data.ProfileStorage.class);profilesConstructor.setAccessible(true);
        var profiles=profilesConstructor.newInstance(new com.chi__you.cuisinejournal.data.ProfileStorage(java.nio.file.Path.of("build/test-extraction-unused")));
        var online=ProfileManager.class.getDeclaredField("online");online.setAccessible(true);
        @SuppressWarnings("unchecked") var onlineProfiles=(Map<UUID,CulinaryProfile>)online.get(profiles);onlineProfiles.put(uuid,profile);
        var server=mock(net.minecraft.server.MinecraftServer.class);var level=mock(net.minecraft.server.level.ServerLevel.class);
        when(server.getPlayerList()).thenReturn(mock(net.minecraft.server.players.PlayerList.class));
        var storage=mock(net.minecraft.world.level.storage.DimensionDataStorage.class);
        var levels=net.minecraft.server.MinecraftServer.class.getDeclaredField("levels");levels.setAccessible(true);
        levels.set(server,Map.of(net.minecraft.world.level.Level.OVERWORLD,level));
        when(level.getDataStorage()).thenReturn(storage);
        var saved=new HashMap<String,net.minecraft.world.level.saveddata.SavedData>();
        when(storage.computeIfAbsent(any(),anyString())).thenAnswer(call -> saved.computeIfAbsent(call.getArgument(1),
                key -> ((net.minecraft.world.level.saveddata.SavedData.Factory<?>)call.getArgument(0)).constructor().get()));
        var serverField=ServerPlayer.class.getDeclaredField("server");serverField.setAccessible(true);serverField.set(player,server);
        var config=com.chi__you.cuisinejournal.config.ConfigManager.server();boolean mastery=config.mastery.enabled;config.mastery.enabled=false;
        var inventory=new Inventory(player);when(player.getInventory()).thenReturn(inventory);
        try {
            profilesField.set(null,profiles);
            action.run(player,profile,current);
        } finally {
            current.set(null,previous);profilesField.set(null,previousProfiles);config.mastery.enabled=mastery;ProductionTracker.clear();
        }
    }

    private void checkExtraction(boolean shift,int produced,int accepted) throws Exception {
        withPlayer((player,profile,current) -> {
            var uuid=player.getUUID();
            var food=BuiltInRegistries.ITEM.getKey(Items.COOKED_CHICKEN);
            var entry=new MealEntry(food,Items.COOKED_CHICKEN,"minecraft",List.of(),Set.of(CookingMethod.SMOKING),Set.of(),FoodCategory.OTHER_FOOD,6,.6F);
            var constructor=CulinaryRegistry.class.getDeclaredConstructor(Map.class,List.class,CulinaryAudit.class,List.class,Map.class,Map.class);constructor.setAccessible(true);
            var registry=constructor.newInstance(Map.of(food,entry),List.of(entry),CulinaryAudit.EMPTY,List.of(),Map.of(),Map.of());
            var station=new SmokerBlockEntity(BlockPos.ZERO,Blocks.SMOKER.defaultBlockState());station.setItem(2,new ItemStack(Items.COOKED_CHICKEN,produced));
            var ledger=new ProductionLedger();ledger.append(2,new ProductionLedger.Batch(food+"|",produced,Set.of(uuid),Set.of(),"minecraft:smoking"));
        station.getPersistentData().put("cuisinejournal:production",ledger.save());
            var menu=new Menu(station);player.containerMenu=menu;current.set(null,registry);
            ItemStack result;
            if(shift){
                result=ProductionTracker.quickMoveOutput(player,menu,menu.slots.getFirst());
            }else{
                result=menu.slots.getFirst().tryRemove(accepted,Integer.MAX_VALUE,player).orElseThrow();
            }
            assertEquals(accepted,profile.meal(food).prepared());
            assertEquals(accepted,profile.streaks().mealsOn(0),"today counts portions, not extraction operations");
            assertEquals(accepted,profile.records().mostMealsInOneDay());
            assertEquals(produced-accepted,station.getItem(2).getCount());
            assertNull(MealStamp.read(result),"disabled stars preserve an unstamped result");
            ProductionTracker.endClick();assertEquals(accepted,profile.meal(food).prepared());
        });
    }

    private static final class Bench extends AbstractContainerMenu {
        final CraftingContainer grid = new TransientCraftingContainer(this,3,3);
        final ResultContainer result = new ResultContainer();
        Bench(ServerPlayer player){super(null,0);addSlot(new ResultSlot(player,grid,result,0,0,0));}
        @Override public boolean stillValid(Player player){return true;}
        @Override public ItemStack quickMoveStack(Player player,int index){throw new AssertionError();}
    }

    @Test void threeRecipesOnBenchAndBlockheadsPreserveStorageAndCreditEight() throws Exception {
        for (boolean kitchen : List.of(false,true)) withPlayer((player,profile,current) -> {
            var food=BuiltInRegistries.ITEM.getKey(Items.BREAD);var crate=BuiltInRegistries.ITEM.getKey(Items.BAKED_POTATO);
            var items=Map.of(food,Items.BREAD,crate,Items.BAKED_POTATO);
            var pack=new IngredientStorageCycles.Production(true,1,Collections.nCopies(9,new RecipeEntry.IngredientSlot(List.of(food))));
            var unpack=new IngredientStorageCycles.Production(true,9,List.of(new RecipeEntry.IngredientSlot(List.of(crate))));
            var cook=new IngredientStorageCycles.Production(true,8,Collections.nCopies(2,new RecipeEntry.IngredientSlot(List.of(crate))));
            var entries=new HashMap<net.minecraft.resources.ResourceLocation,MealEntry>();
            items.forEach((id,item)->entries.put(id,new MealEntry(id,item,"minecraft",List.of(),Set.of(CookingMethod.CRAFTING),Set.of(),FoodCategory.OTHER_FOOD,4,.4F)));
            var ctor=CulinaryRegistry.class.getDeclaredConstructor(Map.class,List.class,CulinaryAudit.class,List.class,Map.class,Map.class,Map.class,Set.class);ctor.setAccessible(true);
            var registry=ctor.newInstance(entries,List.copyOf(entries.values()),CulinaryAudit.EMPTY,List.of(),Map.of(),Map.of(),Map.of(crate,List.of(pack),food,List.of(unpack,cook)),Set.of());
            current.set(null,registry);
            assertFalse(registry.isRepacking(food,Set.of(crate)));
            for (var recipe:List.of(pack,unpack,cook)) {
                var input=items.get(recipe.inputs().getFirst().items().getFirst());var output=recipe==pack?crate:food;
                var result=new ItemStack(items.get(output),recipe.count());
                if(recipe==unpack){new MealStamp(4,true,5,new UUID(4,8),"Original").write(result);com.chi__you.cuisinejournal.data.StackData.putInt(result,"test:marker",73);}
                var expected=result.copy();long before=profile.meal(output).prepared(),xp=profile.cookingXp();
                var menu=new Bench(player);player.containerMenu=menu;
                if(kitchen){
                    BlockheadsKitchen.beginCraft(menu);
                    for(var slot:recipe.inputs())BlockheadsKitchen.craftingInput(menu,new ItemStack(input));
                    BlockheadsKitchen.crafted(menu,player,result);
                }else{
                    ProductionTracker.beginMenu(player,menu);
                    for(int slot=0;slot<recipe.inputs().size();slot++)menu.grid.setItem(slot,new ItemStack(input,32));
                    ProductionTracker.endOperation(player);menu.result.setItem(0,result);
                    result=menu.slots.getFirst().tryRemove(recipe.count(),Integer.MAX_VALUE,player).orElseThrow();
                }
                assertEquals(recipe.count(),result.getCount());
                if(recipe!=cook){assertTrue(ItemStack.isSameItemSameComponents(expected,result));assertEquals(before,profile.meal(output).prepared());assertEquals(xp,profile.cookingXp());}
                else {assertNull(MealStamp.read(result),"disabled stars preserve an unstamped result");assertEquals(before+8,profile.meal(output).prepared());assertTrue(profile.cookingXp()>xp);}
                System.out.printf("STORAGE_CRAFT %s %d->%d prepared=%d xp=%d%n",kitchen?"Blockheads adapter":"Workbench",recipe.inputs().size(),recipe.count(),profile.meal(output).prepared()-before,profile.cookingXp()-xp);
            }
            // A public credit with only a set has no recipe counts; its amount is the awarded quantity.
            com.chi__you.cuisinejournal.progression.ProgressionService.credit(new CulinaryCredit(player,food,3,CookingMethod.CRAFTING,CulinaryCredit.Source.API,Set.of(crate),false));
            assertEquals(11,profile.meal(food).prepared());
        });
    }

    @Test void reversibleStorageIsNotCookingButAnAddedIngredientIs() {
        var food=net.minecraft.resources.ResourceLocation.parse("farmersdelight:cabbage");
        var crate=net.minecraft.resources.ResourceLocation.parse("farmersdelight:cabbage_crate");
        var slot=new RecipeEntry.IngredientSlot(List.of(food));
        var pack=new IngredientStorageCycles.Production(true,1,Collections.nCopies(9,slot));
        var unpack=new IngredientStorageCycles.Production(true,9,List.of(new RecipeEntry.IngredientSlot(List.of(crate))));
        var pairs=IngredientStorageCycles.pairs(Map.of(crate,List.of(pack),food,List.of(unpack)));
        assertTrue(IngredientStorageCycles.storage(food,Set.of(crate),pairs));
        assertTrue(IngredientStorageCycles.storage(crate,Set.of(food),pairs));
        assertFalse(IngredientStorageCycles.storage(food,Set.of(crate,net.minecraft.resources.ResourceLocation.parse("minecraft:egg")),pairs));
        assertTrue(IngredientStorageCycles.pairs(Map.of(crate,List.of(pack),food,List.of(new IngredientStorageCycles.Production(true,8,unpack.inputs())))).isEmpty());
    }
}
