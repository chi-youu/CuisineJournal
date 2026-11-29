package com.chi__you.cuisinejournal.skills;

/** One saturated-food healing attempt; the actual heal may be gated or recomputed by another mod. */
public final class SaturatedHealingScope {
    private static final ThreadLocal<Frame> CURRENT = new ThreadLocal<>();
    private static final class Frame {
        final Object player;
        boolean saturated;
        Frame(Object player) { this.player = player; }
    }
    private SaturatedHealingScope() {}

    public static void during(Object player, Runnable tick) {
        Frame previous = CURRENT.get();
        CURRENT.set(new Frame(player));
        try { tick.run(); }
        finally {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }

    public static void mark(Object player) {
        Frame frame = CURRENT.get();
        if (frame != null && frame.player == player) frame.saturated = true;
    }

    public static boolean claim(Object player) {
        Frame frame = CURRENT.get();
        if (frame == null || frame.player != player || !frame.saturated) return false;
        frame.saturated = false;
        return true;
    }
}
