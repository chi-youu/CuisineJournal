package com.chi__you.cuisinejournal.tracking;

import com.chi__you.cuisinejournal.compat.HostClasses;
import com.chi__you.cuisinejournal.compat.HostReflection;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import java.util.List;

/** Verified stove families expose either an item handler or the older Nether's Delight list. */
public final class StoveWorkstations {
    private StoveWorkstations() {}

    public static boolean supports(Object owner) {
        return HostClasses.matches(owner,
                "vectorwing.farmersdelight.common.block.entity.AbstractStoveBlockEntity",
                "umpaz.nethersdelight.common.block.entity.AbstractStoveBlockEntity",
                "com.renyigesai.immortalers_delight.api.farmersdelight.AbstractStoveBlockEntity",
                "com.axedgaming.endersdelight.block.entity.EndstoneStoveBlockEntity");
    }

    private static Object inventory(Object owner) {
        Object items=HostReflection.invoke(owner,"getItems");
        return items==null?HostReflection.invoke(owner,"getInventory"):items;
    }

    public static int slots(Object owner) {
        Object items=inventory(owner);
        return items instanceof IItemHandler handler?handler.getSlots():items instanceof List<?> list?list.size():0;
    }

    public static ItemStack stack(Object owner,int slot) {
        if(slot<0)return ItemStack.EMPTY;
        Object items=inventory(owner);
        if(items instanceof IItemHandler handler&&slot<handler.getSlots())return handler.getStackInSlot(slot);
        if(items instanceof List<?> list&&slot<list.size()&&list.get(slot) instanceof ItemStack stack)return stack;
        return ItemStack.EMPTY;
    }

    public static boolean ready(Object owner,int slot) {
        Object progress=HostReflection.field(owner,"cookingProgress");
        Object total=HostReflection.field(owner,"cookingTime");
        if(progress==null)progress=HostReflection.field(owner,"cookingTimes");
        if(total==null)total=HostReflection.field(owner,"cookingTimesTotal");
        return progress instanceof int[] elapsed&&total instanceof int[] duration&&slot>=0
                &&slot<elapsed.length&&slot<duration.length&&duration[slot]>0&&elapsed[slot]>=duration[slot];
    }
}
