package com.chi__you.cuisinejournal.food;

import com.chi__you.cuisinejournal.mixin.food.BlockInteractionAccess;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Preserve the native phase and PASS-vs-SKIP result across legacy domain scopes. */
public final class BlockInteractionCalls {
    private static final ThreadLocal<Deque<Phase>> PHASES = ThreadLocal.withInitial(ArrayDeque::new);
    private static final class Phase {
        final ItemStack stack;
        ItemInteractionResult nativeResult;
        Phase(ItemStack stack) { this.stack = stack; }
    }
    private BlockInteractionCalls() {}

    public static InteractionResult withoutItem(Supplier<InteractionResult> call) {
        var frames = PHASES.get();
        frames.push(new Phase(null));
        try { return call.get(); }
        finally { frames.pop(); if (frames.isEmpty()) PHASES.remove(); }
    }
    public static ItemInteractionResult withItem(ItemStack stack, Supplier<InteractionResult> call) {
        var frames = PHASES.get();
        var phase = new Phase(stack);
        frames.push(phase);
        try {
            InteractionResult result = call.get();
            if (phase.nativeResult != null && phase.nativeResult.result() == result) return phase.nativeResult;
            return switch (result) {
                case SUCCESS, SUCCESS_NO_ITEM_USED -> ItemInteractionResult.SUCCESS;
                case CONSUME -> ItemInteractionResult.CONSUME;
                case CONSUME_PARTIAL -> ItemInteractionResult.CONSUME_PARTIAL;
                case FAIL -> ItemInteractionResult.FAIL;
                case PASS -> ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            };
        } finally { frames.pop(); if (frames.isEmpty()) PHASES.remove(); }
    }
    public static InteractionResult use(Block block, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        var frame = PHASES.get().peek();
        if (frame == null) throw new IllegalStateException("Block interaction requires its native phase");
        var access = (BlockInteractionAccess)block;
        if (frame.stack == null) return access.cuisinejournal$withoutItem(state, level, pos, player, hit);
        frame.nativeResult = access.cuisinejournal$withItem(frame.stack, state, level, pos, player, hand, hit);
        return frame.nativeResult.result();
    }
}
