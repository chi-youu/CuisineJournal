package com.chi__you.cuisinejournal.client.compat;

import com.chi__you.cuisinejournal.mixin.client.UnificationCreativeTabsAccessor;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "cuisinejournal", value = Dist.CLIENT)
public final class UnificationDisplayRefresh {
    private static int pending;
    private UnificationDisplayRefresh() {}

    @SubscribeEvent
    public static void tagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) pending = 2;
    }

    @EventBusSubscriber(modid = "cuisinejournal", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Creative {
        @SubscribeEvent
        public static void build(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) {
            var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                    com.chi__you.cuisinejournal.compat.UnificationRules.HIDDEN);
            var removed = new java.util.ArrayList<net.minecraft.world.item.ItemStack>();
            for (var stack : event.getParentEntries()) if (stack.is(tag)) removed.add(stack);
            for (var stack : event.getSearchEntries()) if (stack.is(tag)) removed.add(stack);
            removed.forEach(stack -> event.remove(stack, net.minecraft.world.item.CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS));
        }
    }

    public static void tick() {
        if (pending == 0 || --pending != 0) return;
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        UnificationCreativeTabsAccessor.cuisinejournal$invalidate(null);
        if (net.neoforged.fml.ModList.get().isLoaded("jei"))
            CuisineJournalJeiPlugin.refreshUnifiedItems();
    }

    public static void clear() { pending = 0; }
}
