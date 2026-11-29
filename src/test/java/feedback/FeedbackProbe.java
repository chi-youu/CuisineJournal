package feedback;
import com.chi__you.cuisinejournal.tracking.*;
import com.chi__you.cuisinejournal.culinary.MealStamp;
import com.chi__you.cuisinejournal.food.IngredientProvenance;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import java.util.*;
@Mod("feedbackprobe") public class FeedbackProbe {
    public FeedbackProbe(){ MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, this::started); }
    private static void check(boolean ok,String why){ if(!ok)throw new AssertionError(why); }
    private void started(ServerStartedEvent e){ var server=e.getServer(); var level=server.overworld();
        try {
            var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"PickupProbe"));
            var stack=new ItemStack(Items.KELP,3); var batch=new ProductionLedger.Batch("minecraft:kelp",3,Set.of(player.getUUID()),Set.of(),"youkaisfeasts:drying_rack");
            stack.getOrCreateTag().put(ProductionTracker.PENDING,ProductionLedger.writeBatch(batch));
            var drop=new ItemEntity(level,0,100,0,stack); drop.setNoPickUpDelay(); drop.playerTouch(player);
            check(drop.isRemoved()&&player.getInventory().countItem(Items.KELP)==3,"last-key drop did not enter inventory once");
            System.out.println("PICKUP PASS pending-only drop accepted 3/3 via playerTouch");
            ItemStack normal = single(level, 0, Items.IRON_ORE, Items.RAW_IRON, 3, "raw_iron_from_iron_ore");
            ItemStack deep = single(level, 1, Items.DEEPSLATE_IRON_ORE, Items.RAW_IRON, 3, "raw_iron_from_deepslate_iron_ore");
            // Check the machine output itself before inventory legacy normalization can run.
            plain(normal);
            plain(deep);
            var inventory = player.getInventory();
            inventory.clearContent();
            inventory.setItem(0, new ItemStack(Items.RAW_IRON));
            check(inventory.add(normal) && inventory.add(deep) && normal.isEmpty() && deep.isEmpty()
                    && inventory.getItem(0).getCount() == 7 && inventory.countItem(Items.RAW_IRON) == 7,
                    "vanilla, iron ore and deepslate iron ore outputs did not merge in inventory slot 0");
            ItemStack oldIron = new ItemStack(Items.RAW_IRON, 3);
            var oldQuality = new net.minecraft.nbt.CompoundTag();
            oldQuality.putInt("stars", 2);
            oldQuality.putInt("starCap", 5);
            oldIron.getOrCreateTag().put(MealStamp.ROOT, oldQuality);
            var oldSources = new net.minecraft.nbt.ListTag();
            oldSources.add(net.minecraft.nbt.StringTag.valueOf("minecraft:deepslate_iron_ore"));
            oldIron.getOrCreateTag().put(IngredientProvenance.KEY, oldSources);
            check(inventory.add(oldIron) && inventory.getItem(0).getCount() == 10,
                    "old deep-ore iron did not join the seven new/vanilla items through inventory insertion");
            plain(single(level, 2, Items.COBBLESTONE, Items.SMOOTH_STONE, 1, "smooth_stone_from_cobblestone"));
            plain(single(level, 3, Items.COAL_ORE, Items.COAL, 3, "coal_from_coal_ore"));
            plain(single(level, 4, Items.BEETROOT, Items.RED_DYE, 2, "red_dye_from_beetroot"));
            ItemStack wheat = new ItemStack(Items.WHEAT);
            var obsolete = new net.minecraft.nbt.CompoundTag();
            obsolete.putInt("stars", 2);
            wheat.getOrCreateTag().put(MealStamp.ROOT, obsolete);
            wheat.getOrCreateTag().putInt(com.chi__you.cuisinejournal.food.KaleidoscopeFood.QUALITY, 1);
            IngredientProvenance.sources(wheat, List.of(new ItemStack(Items.APPLE)));
            Item flour = hostItem("flour");
            var wheatRecipe = recipe(level, "flour_from_wheat");
            ItemStack ground = mill(level, 5, wheat, wheatRecipe).get(0);
            ingredient(ground, flour, "minecraft:wheat", "minecraft:apple");
            ingredient(single(level, 6, Items.WHEAT_SEEDS, hostItem("oil"), 1, "oil_from_seeds"), hostItem("oil"), "minecraft:wheat_seeds");

            // Exercise the native batch callback with a guaranteed material AND ingredient in the same recipe.
            var rows = new ArrayList<Object>();
            var recipeClass = wheatRecipe.getClass();
            var results = recipeClass.getMethod("results");
            rows.addAll((List<?>) results.invoke(recipe(level, "smooth_stone_from_cobblestone")));
            rows.addAll((List<?>) results.invoke(wheatRecipe));
            var mixed = recipeClass.getConstructor(ResourceLocation.class, net.minecraft.world.item.crafting.Ingredient.class, List.class)
                    .newInstance(ResourceLocation.parse("feedbackprobe:mixed"), net.minecraft.world.item.crafting.Ingredient.of(Items.WHEAT), rows);
            var outputs = mill(level, 7, wheat, mixed);
            check(outputs.size() == 2, "expected both mixed outputs, got " + outputs);
            for (ItemStack output : outputs) {
                if (output.is(flour)) ingredient(output, flour, "minecraft:wheat", "minecraft:apple");
                else { check(output.is(Items.SMOOTH_STONE), "unexpected mixed output " + output); plain(output); }
            }
            System.out.println("MILL PASS inventory slot 0 = 7 raw iron, 10 after old stack inserted; stone, coal, dye native; flour/oil retain sources only; mixed outputs and obsolete input quality verified");
        } catch(Throwable t){ t.printStackTrace(); } finally { server.halt(false); }
    }
    private static Item hostItem(String path) {
        var key = ResourceLocation.parse("kaleidoscope_cookery:" + path);
        check(BuiltInRegistries.ITEM.containsKey(key), "missing item " + key);
        return BuiltInRegistries.ITEM.get(key);
    }
    private static Object recipe(ServerLevel level, String name) {
        return level.getRecipeManager().byKey(ResourceLocation.parse("kaleidoscope_cookery:millstone/" + name)).orElseThrow();
    }
    private static void plain(ItemStack stack) {
        check(ItemStack.isSameItemSameTags(stack, new ItemStack(stack.getItem())), "ordinary output carries extra data: " + stack.getTag());
    }
    private static void ingredient(ItemStack stack, Item item, String... sources) {
        check(stack.is(item) && stack.getCount() == 1, "wrong ingredient " + stack);
        var actual = IngredientProvenance.sources(stack);
        check(actual != null && actual.containsAll(List.of(sources)), "wrong sources: " + actual);
        check(!stack.getTag().contains(MealStamp.ROOT) && !com.chi__you.cuisinejournal.food.KaleidoscopeFood.quality(stack)
                && !stack.getTag().contains(ProductionTracker.PENDING), "ingredient carries a grade or claim: " + stack.getTag());
    }
    private ItemStack single(ServerLevel level, int offset, Item input, Item expected, int count, String name) throws Exception {
        var outputs = mill(level, offset, new ItemStack(input), recipe(level, name));
        check(outputs.size() == 1 && outputs.get(0).is(expected) && outputs.get(0).getCount() == count,
                name + " produced " + outputs);
        return outputs.get(0);
    }
    private List<ItemStack> mill(ServerLevel level, int offset, ItemStack input, Object recipe) throws Exception {
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("kaleidoscope_cookery:millstone"));
        var pos = new BlockPos(offset, 100, 0);
        level.removeBlock(pos, false);
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        var be = Objects.requireNonNull(level.getBlockEntity(pos));
        var type = be.getClass();
        var put = type.getMethod("onPutItem", Level.class, ItemStack.class);
        check((boolean) put.invoke(be, level, input.copy()), "host did not accept " + input);
        var produce = type.getDeclaredMethod("lambda$tick$4", recipe.getClass());
        produce.setAccessible(true);
        KaleidoscopeProduction.begin(be, null);
        try { produce.invoke(be, recipe); } finally { KaleidoscopeProduction.end(be); }
        var handler = (IItemHandler) type.getMethod("getOutputs").invoke(be);
        List<ItemStack> output = new ArrayList<>();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (!handler.getStackInSlot(slot).isEmpty()) output.add(handler.getStackInSlot(slot).copy());
        }
        return output;
    }
}
