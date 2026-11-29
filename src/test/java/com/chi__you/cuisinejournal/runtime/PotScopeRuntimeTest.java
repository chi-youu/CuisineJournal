package com.chi__you.cuisinejournal.runtime;

import com.chi__you.cuisinejournal.tracking.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.*;
import vectorwing.farmersdelight.testing.CookingPotBlockEntity;
import java.util.*;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PotScopeRuntimeTest {
    private static final UUID A = new UUID(1, 1), B = new UUID(1, 2);
    @BeforeAll static void bootstrap() { net.minecraft.SharedConstants.tryDetectVersion(); net.minecraft.server.Bootstrap.bootStrap(); }
    @AfterEach void clear() { ProductionTracker.clear(); }
    static CookingPotBlockEntity pot(UUID cook) {
        var pot = new CookingPotBlockEntity(); pot.setLevel(mock(Level.class));
        pot.getInventory().setStackInSlot(0, new ItemStack(Items.CARROT, 8));
        var ledger = new ProductionLedger(); ledger.syncInput(0, "minecraft:carrot|", 8, cook);
        pot.getPersistentData().put("cuisinejournal:production", ledger.save());
        return pot;
    }
    static boolean cook(CookingPotBlockEntity pot, BooleanSupplier host) {
        try (var scope = ProductionTracker.openPotCooking(pot)) { return host.getAsBoolean(); }
    }
    static ProductionLedger.Batch batch(CookingPotBlockEntity pot) {
        return ProductionLedger.load(pot.getPersistentData().getCompound("cuisinejournal:production")).peek(6);
    }
    static void output(CookingPotBlockEntity pot) {
        var inventory = pot.getInventory(); var meal = inventory.getStackInSlot(6);
        if (meal.isEmpty()) inventory.setStackInSlot(6, new ItemStack(Items.COOKED_CHICKEN)); else meal.grow(1);
    }
    static void consume(CookingPotBlockEntity pot) { pot.getInventory().getStackInSlot(0).shrink(1); }
    static void done(CookingPotBlockEntity pot, int count, UUID cook) {
        assertEquals(count, batch(pot).count()); assertEquals(Set.of(cook), batch(pot).contributors());
    }
    @Test void cancelledAndFailedCallsRecordOnlyActualMeals() {
        var pot = pot(A); var failure = new IllegalStateException("host");
        assertFalse(cook(pot, () -> false));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> cook(pot, () -> { consume(pot); throw failure; })));
        assertNull(batch(pot));
        assertFalse(cook(pot, () -> { consume(pot); output(pot); return false; })); done(pot, 1, A);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> cook(pot, () -> { consume(pot); output(pot); throw failure; })));
        done(pot, 2, A);
    }
    @Test void nestedChangesAreExcludedEvenWhenOuterMealIsHalfFinished() {
        var a = pot(A); var b = pot(B);
        cook(a, () -> {
            output(a); // Native process writes its output before consuming the ingredients.
            cook(a, () -> { cook(a, () -> { consume(a); output(a); return false; }); return true; });
            cook(b, () -> { consume(b); output(b); return true; });
            consume(a); return true;
        });
        done(a, 2, A); done(b, 1, B);
        var partial = pot(A);
        cook(partial, () -> { cook(partial, () -> { consume(partial); return false; }); output(partial); return false; });
        assertNull(batch(partial), "unrelated one-sided changes cannot establish a cooked meal");
    }
    @Test void expiredHandleCannotConsumeNewFrameOrPersistentBatch() {
        var pot = pot(B);
        for (Runnable cleanup : List.<Runnable>of(ProductionTracker::expireFrames, ProductionTracker::clear)) {
            var old = ProductionTracker.openPotCooking(pot); cleanup.run();
            cook(pot, () -> { old.close(); consume(pot); output(pot); return true; });
        }
        done(pot, 2, B);
        var stale = ProductionTracker.openPotCooking(pot); pot.setRemoved(); output(pot); stale.close();
        done(pot, 2, B);
    }
}
