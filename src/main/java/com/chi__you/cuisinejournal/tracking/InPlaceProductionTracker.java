package com.chi__you.cuisinejournal.tracking;

import com.chi__you.cuisinejournal.compat.HostReflection;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.*;

/** Steamer rack data holds a single input/result item; provenance is persisted with the rack. */
public final class InPlaceProductionTracker {
    private static final String KEY="cuisinejournal:rack_production";
    private static final ProductionFrames<Deque<Snapshot>> COOKING = ProductionFrames.stack();

    public static final class Snapshot implements AutoCloseable {
        private final BlockEntity owner;
        private final Object data;
        private final int slot;
        private ItemStack before;

        private Snapshot(BlockEntity owner, Object data, int slot) {
            this.owner = owner;
            this.data = data;
            this.slot = slot;
            before = stack(data).copy();
        }

        private void recordChange() {
            if (owner.isRemoved() || index(owner, data) != slot) return;
            ItemStack after = stack(data);
            if (!before.isEmpty() && !after.isEmpty() && !ItemStack.isSameItemSameComponents(before, after)) {
                var ledger = ledger(owner);
                var batch = ledger.produce(Map.of(slot, before.getCount()), identity(after), after.getCount(), YoukaiWorkstations.method(owner, "steaming"));
                ledger.append(slot, batch);
                ledger.adoptInput(slot, identity(after), after.getCount(), batch);
                save(owner, ledger);
            }
            before = after.copy();
        }

        @Override public void close() {
            var frames = COOKING.get();
            if (!frames.removeFirstOccurrence(this)) return; // Expired or already closed.
            var parent = active(frames, owner, data);
            if (frames.isEmpty()) COOKING.remove();
            try {
                recordChange();
            } finally {
                if (parent != null) parent.before = stack(data).copy();
            }
        }
    }

    private static Snapshot active(Deque<Snapshot> frames, BlockEntity owner, Object data) {
        for (var frame : frames) if (frame.owner == owner && frame.data == data) return frame;
        return null;
    }
    private InPlaceProductionTracker() {}
    private static String identity(ItemStack stack){return stack.isEmpty()?"":BuiltInRegistries.ITEM.getKey(stack.getItem())+"|"+Objects.toString(com.chi__you.cuisinejournal.data.StackData.read(stack),"");}
    private static ItemStack stack(Object data){Object stack=HostReflection.field(data,"stack");return stack instanceof ItemStack item?item:ItemStack.EMPTY;}
    private static int index(BlockEntity be,Object data) {
        Object racks=HostReflection.field(be,"racks");if(!(racks instanceof List<?> list))return -1;
        for(int r=0;r<list.size();r++) {
            Object raw=HostReflection.field(list.get(r),"list");if(!(raw instanceof Object[] items))continue;
            for(int i=0;i<items.length;i++)if(items[i]==data)return r*4+i;
        }
        return -1;
    }
    private static ProductionLedger ledger(BlockEntity be){return ProductionLedger.load(be.getPersistentData().getCompound(KEY));}
    private static void save(BlockEntity be,ProductionLedger ledger){be.getPersistentData().put(KEY,ledger.save());be.setChanged();}
    public static Snapshot begin(Object data, BlockEntity owner) {
        if (owner.getLevel() == null || owner.getLevel().isClientSide || owner.isRemoved()) return null;
        int slot = index(owner, data);
        if (slot < 0) return null;
        var frames = COOKING.get();
        var parent = active(frames, owner, data);
        if (parent != null) parent.recordChange();
        var frame = new Snapshot(owner, data, slot);
        var ledger = ledger(owner);
        ledger.syncInput(slot, identity(frame.before), frame.before.getCount(), null);
        save(owner, ledger);
        frames.push(frame);
        return frame;
    }
    public static void inserted(Object data,BlockEntity be,ItemStack before,ServerPlayer player) {
        if(be.getLevel()==null||be.getLevel().isClientSide||active(COOKING.get(), be, data) != null)return;
        int index=index(be,data);if(index<0)return;ItemStack after=stack(data);var ledger=ledger(be);
        int held=ItemStack.isSameItemSameComponents(before,after)?before.getCount():0;
        ledger.syncInput(index,identity(after),held,null);ledger.syncInput(index,identity(after),after.getCount(),player==null?null:player.getUUID());
        if(held==0)ledger.syncOutput(index,identity(after),0,YoukaiWorkstations.method(be,"steaming"));save(be,ledger);
    }
    public static ItemStack claim(BlockEntity be,Object rack,int slot,ServerPlayer player,ItemStack item) {
        Object racks=HostReflection.field(be,"racks");if(!(racks instanceof List<?> list))return item;
        int r=list.indexOf(rack);if(r<0)return item;int index=r*4+slot;
        var ledger=ledger(be);var batch=ledger.peek(index);
        if(batch!=null&&batch.identity().equals(identity(item))) {
            ProductionTracker.claimBatch(player,item,batch,CulinaryCredit.Source.INTERACTION);
            ledger.take(index,item.getCount());ledger.syncInput(index,"",0,null);save(be,ledger);
        }
        return item;
    }
    public static void withdrawn(BlockEntity be,Object rack,int slot) {
        Object raw=HostReflection.field(be,"racks");if(!(raw instanceof List<?> racks))return;
        int r=racks.indexOf(rack);if(r<0)return;var ledger=ledger(be);int index=r*4+slot;
        ledger.syncInput(index,"",0,null);ledger.syncOutput(index,"",0,YoukaiWorkstations.method(be,"steaming"));save(be,ledger);
    }
    public static void removedRack(BlockEntity be) {
        Object raw=HostReflection.field(be,"racks");if(!(raw instanceof List<?> racks)||racks.isEmpty())return;
        Object rack=racks.get(racks.size()-1);Object[] items=(Object[])HostReflection.field(rack,"list");
        for(int i=0;i<items.length;i++){Object value=items[i]==null?null:HostReflection.field(items[i],"stack");
            if(value instanceof ItemStack item&&!item.isEmpty())claim(be,rack,i,ProductionTracker.actor(),item);withdrawn(be,rack,i);}
    }
    public static void clear(){COOKING.remove();}
}
