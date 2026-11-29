package com.chi__you.cuisinejournal.runtime;

import com.chi__you.cuisinejournal.tracking.KaleidoscopeServings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Calls the real serving bridge without launching a world or loading optional host classes. */
public final class KaleidoscopePourRuntimeTest {
    public interface TeapotSource { ItemStack getPourOut(ItemStack stack,Level level); }
    public static class cookeryCup extends Block {
        public cookeryCup(){super(BlockBehaviour.Properties.of());}
        public IntegerProperty getTeaCountProperty(){return COUNT;}
    }
    private static final IntegerProperty COUNT=IntegerProperty.create("tea_count",0,4);
    @BeforeAll
    static void bootstrap(){net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();}

    @Test
    void successfulPourReadsNativeResultWithTheActualLevel(){
        var level=mock(Level.class);var block=mock(cookeryCup.class);
        when(block.getTeaCountProperty()).thenReturn(COUNT);
        var before=mock(BlockState.class);var after=mock(BlockState.class);
        when(before.getBlock()).thenReturn(block);when(after.getBlock()).thenReturn(block);
        when(before.getValue(COUNT)).thenReturn(0);when(after.getValue(COUNT)).thenReturn(1);
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(after);
        var item=mock(Item.class,withSettings().extraInterfaces(TeapotSource.class));
        when(item.asItem()).thenReturn(item);when(item.components()).thenReturn(DataComponents.COMMON_ITEM_COMPONENTS);
        var pot=new ItemStack(item);var original=pot.copy();var tea=new ItemStack(Items.HONEY_BOTTLE,3);
        when(((TeapotSource)item).getPourOut(any(ItemStack.class),same(level))).thenReturn(tea);
        assertEquals(InteractionResult.SUCCESS,KaleidoscopeServings.use(level,BlockPos.ZERO,before,pot,()->InteractionResult.SUCCESS));
        var source=org.mockito.ArgumentCaptor.forClass(ItemStack.class);
        verify((TeapotSource)item).getPourOut(source.capture(),same(level));
        assertTrue(ItemStack.matches(source.getValue(),original));assertNotSame(source.getValue(),pot);
        assertTrue(ItemStack.matches(pot,original));assertEquals(3,tea.getCount());
    }

    @Test
    void rejectedInteractionDoesNotQueryOrCreateAPouredServing(){
        var level=mock(Level.class);var block=mock(cookeryCup.class);
        var before=mock(BlockState.class);when(before.getBlock()).thenReturn(block);
        when(level.getBlockState(BlockPos.ZERO)).thenReturn(before);
        when(block.getTeaCountProperty()).thenReturn(COUNT);when(before.getValue(COUNT)).thenReturn(1);
        var item=mock(Item.class,withSettings().extraInterfaces(TeapotSource.class));
        when(item.asItem()).thenReturn(item);when(item.components()).thenReturn(DataComponents.COMMON_ITEM_COMPONENTS);
        var pot=new ItemStack(item);
        assertEquals(InteractionResult.PASS,KaleidoscopeServings.use(level,BlockPos.ZERO,before,pot,()->InteractionResult.PASS));
        verify((TeapotSource)item,never()).getPourOut(any(ItemStack.class),any(Level.class));assertEquals(1,pot.getCount());
    }
}
