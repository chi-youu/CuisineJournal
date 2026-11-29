package com.chi__you.storageprobe;

import com.chi__you.cuisinejournal.culinary.MealStamp;
import com.chi__you.cuisinejournal.culinary.ProfileManager;
import com.chi__you.cuisinejournal.recipe.CulinaryRegistries;
import com.chi__you.cuisinejournal.tracking.ProductionTracker;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.UUID;

/** Runs in an isolated server with the published Cooking for Blockheads host and three test recipes. */
@Mod("storagecraftprobe")
public final class StorageCraftProbe {
    public StorageCraftProbe() { MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, this::verify); }

    private void verify(ServerStartedEvent event) {
        var server = event.getServer();
        try {
            for (boolean kitchen : new boolean[]{false, true}) {
                var player = FakePlayerFactory.get(server.overworld(), new GameProfile(UUID.randomUUID(), kitchen ? "Kitchen" : "Bench"));
                run(player, kitchen, Items.BREAD, 9, Items.BAKED_POTATO, 1, true);
                run(player, kitchen, Items.BAKED_POTATO, 1, Items.BREAD, 9, true);
                run(player, kitchen, Items.BAKED_POTATO, 2, Items.BREAD, 8, false);
            }
            System.out.println("STORAGE_CRAFT_PROBE PASS");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            server.halt(false);
        }
    }

    private static void run(ServerPlayer player, boolean kitchen, Item input, int slots, Item output, int yield, boolean storage) throws Exception {
        var profile = ProfileManager.get().of(player);
        var id = BuiltInRegistries.ITEM.getKey(output);
        check(CulinaryRegistries.current().isTracked(id), "test dish missing " + id);
        var record = profile.meal(id);
        long count = record.prepared(), xp = profile.cookingXp();
        var expected = new ItemStack(output, yield);
        // The unpack recipe carries an existing producer's stamp and a third-party marker.
        var recipeId = net.minecraft.resources.ResourceLocation.parse("storagecraftprobe:" + (slots == 9 ? "pack" : slots == 1 ? "unpack" : "cook"));
        var declared = player.server.getRecipeManager().byKey(recipeId).orElseThrow().getResultItem(player.level().registryAccess());
        check(declared.is(output) && declared.getCount() == yield, "declared yield");
        if (slots == 1) check(MealStamp.isStamped(declared) && declared.getTag().getBoolean("HostMarker"), "old stamp fixture");
        var menu = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(player.level(), BlockPos.ZERO));
        player.containerMenu = menu;
        ItemStack result;
        if (kitchen) {
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(input, 32));
            var requested = NonNullList.withSize(9, ItemStack.EMPTY);
            for (int i = 0; i < slots; i++) requested.set(i, new ItemStack(input));
            var host = Class.forName("net.blay09.mods.cookingforblockheads.KitchenMultiBlock");
            var workstation = host.getMethod("buildFromLocation", Level.class, BlockPos.class).invoke(null, player.level(), BlockPos.ZERO);
            var book = Class.forName("net.blay09.mods.cookingforblockheads.menu.inventory.InventoryCraftBook");
            var matrix = book.getConstructor(AbstractContainerMenu.class).newInstance(menu);
            result = (ItemStack) book.getMethod("tryCraft", ItemStack.class, NonNullList.class, Player.class, host)
                    .invoke(matrix, declared.copy(), requested, player, workstation);
            check(player.getInventory().getItem(0).getCount() == 32 - slots, "kitchen input count");
        } else {
            ProductionTracker.beginMenu(player, menu);
            for (int i = 1; i <= slots; i++) menu.getSlot(i).set(new ItemStack(input, 32));
            ProductionTracker.endOperation(player);
            var slot = menu.getSlot(0);
            check(ItemStack.matches(slot.getItem(), declared), "native workbench recipe");
            result = slot.safeTake(yield, yield, player);
            for (int i = 1; i <= slots; i++) check(menu.getSlot(i).getItem().getCount() == 31, "bench input count");
        }
        check(result.is(expected.getItem()) && result.getCount() == yield, "returned stack " + result);
        if (storage) {
            check(ItemStack.matches(result, declared), "storage changed native result " + result.getTag());
            check(record.prepared() == count && profile.cookingXp() == xp, "storage awarded credit");
        } else {
            check(MealStamp.isStamped(result) && player.getUUID().equals(MealStamp.read(result).cookId()), "cook missing");
            check(record.prepared() == count + yield && profile.cookingXp() > xp, "count or XP");
        }
        System.out.println("STORAGE_CRAFT " + (kitchen ? "Blockheads" : "Workbench") + " " + slots + "->" + yield
                + " prepared=" + (record.prepared() - count) + " xp=" + (profile.cookingXp() - xp));
    }

    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}