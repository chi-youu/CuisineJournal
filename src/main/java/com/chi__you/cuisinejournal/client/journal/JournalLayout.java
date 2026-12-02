package com.chi__you.cuisinejournal.client.journal;

/** Sizes are in Minecraft GUI units, after the player's GUI scale has been applied. */
public final class JournalLayout {
    private JournalLayout() { }

    public static int extent(int viewport, int maximum) {
        int margin = Math.min(20, Math.max(6, viewport / 40));
        return Math.max(1, Math.min(maximum, viewport - margin * 2));
    }

    /** Reserve the actions at the bottom before distributing the sidebar's remaining height. */
    public static int navigationRowHeight(int heightForButtons, int rows, int gap) {
        return Math.max(12, Math.min(20, heightForButtons / rows - gap));
    }
}
