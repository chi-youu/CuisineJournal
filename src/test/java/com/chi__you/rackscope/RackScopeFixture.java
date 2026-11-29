package com.chi__you.rackscope;

import com.chi__you.cuisinejournal.tracking.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.*;
import java.util.*;

public final class RackScopeFixture {
    static class Slot { ItemStack stack = ItemStack.EMPTY; }
    static class Rack { Slot[] list = {new Slot(), new Slot(), new Slot(), new Slot()}; }
    static class Pot extends BlockEntity {
        List<Rack> racks = List.of(new Rack());
        Pot(Level level) { super(BlockEntityType.FURNACE, BlockPos.ZERO, Blocks.FURNACE.defaultBlockState()); setLevel(level); }
        @Override public void setChanged() {}
        ProductionLedger ledger() { return ProductionLedger.load(getPersistentData().getCompound("cuisinejournal:rack_production")); }
    }
    static void insert(Pot pot, Slot data, ServerPlayer cook) {
        data.stack = new ItemStack(Items.POTATO);
        InPlaceProductionTracker.inserted(data, pot, ItemStack.EMPTY, cook);
    }
    static void tick(Pot pot, Slot data, Runnable body) {
        try (var frame = InPlaceProductionTracker.begin(data, pot)) { body.run(); }
    }
    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
    public static void verify(Level level, ServerPlayer first, ServerPlayer second) {
        var a = new Pot(level); var b = new Pot(level);
        var slot = a.racks.get(0).list[0]; var other = b.racks.get(0).list[0];
        var failure = new IllegalStateException("native failure");
        insert(a, slot, first);
        tick(a, slot, () -> {}); // early return / progress only
        try { tick(a, slot, () -> { throw failure; }); } catch (IllegalStateException ex) { check(ex == failure, "host exception lost"); }
        check(a.ledger().peek(0) == null, "invented output before replacement");
        InPlaceProductionTracker.withdrawn(a, a.racks.get(0), 0);
        insert(a, slot, second); insert(b, other, first);
        tick(a, slot, () -> {
            tick(b, other, () -> { other.stack = new ItemStack(Items.BAKED_POTATO); });
            try { tick(a, slot, () -> { slot.stack = new ItemStack(Items.BAKED_POTATO); throw failure; }); }
            catch (IllegalStateException ex) { check(ex == failure, "host exception replaced after output"); }
        });
        var batch = a.ledger().peek(0);
        check(batch.count() == 1 && batch.contributors().equals(Set.of(second.getUUID())), "inner output counted twice or wrong next cook");
        check(b.ledger().peek(0).contributors().equals(Set.of(first.getUUID())), "cross-device ownership");
        var unloaded = new Pot(level); var detached = unloaded.racks.get(0).list[0]; insert(unloaded, detached, first);
        tick(unloaded, detached, () -> { unloaded.racks = List.of(); detached.stack = new ItemStack(Items.BAKED_POTATO); });
        check(unloaded.ledger().peek(0) == null, "removed rack credited");
        for (Runnable cleanup : List.<Runnable>of(ProductionTracker::expireFrames, ProductionTracker::clear)) {
            var old = InPlaceProductionTracker.begin(other,b); cleanup.run();
            InPlaceProductionTracker.withdrawn(b,b.racks.get(0),0); insert(b,other,second);
            tick(b, other, () -> { old.close(); other.stack = new ItemStack(Items.BAKED_POTATO); });
            check(b.ledger().peek(0).contributors().equals(Set.of(second.getUUID())), "abandoned frame consumed new operation");
            check(a.ledger().peek(0).equals(batch), "cleanup destroyed persisted meal");
        }
        var restart = new Pot(level); restart.racks.get(0).list[0].stack = slot.stack.copy();
        restart.getPersistentData().merge(a.getPersistentData().copy());
        InPlaceProductionTracker.claim(restart, restart.racks.get(0), 0, null, restart.racks.get(0).list[0].stack);
        check(restart.ledger().peek(0) == null, "persisted batch not consumed by first claim");
        System.out.println("RACK SCOPE PASS: separate cooks, nested count=1, failures before/after output, detached rack, tick/stop, persisted claim");
    }
}
