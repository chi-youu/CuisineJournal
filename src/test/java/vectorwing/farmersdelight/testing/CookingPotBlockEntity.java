package vectorwing.farmersdelight.testing;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Test-only pot inventory with the verified 0..5/6/7/8 host layout. */
public final class CookingPotBlockEntity extends BlockEntity {
    private final ItemStackHandler inventory=new ItemStackHandler(9);
    public CookingPotBlockEntity(){super(BlockEntityType.FURNACE,BlockPos.ZERO,Blocks.FURNACE.defaultBlockState());}
    public ItemStackHandler getInventory(){return inventory;}
}
