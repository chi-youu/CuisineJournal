package com.chi__you.cuisinejournal.client.hud;

import com.chi__you.cuisinejournal.config.ClientConfig;

/** HUD coordinates are in local units, after the target's scale has been applied. */
public final class TrackingHudLayout {
    public record Position(int x, int y, int width, int height) {}

    private TrackingHudLayout() {}

    public static boolean right(ClientConfig.RecipeHud config) {
        return right(config.anchor);
    }

    public static boolean bottom(ClientConfig.RecipeHud config) {
        return bottom(config.anchor);
    }

    static boolean right(ClientConfig.CookingHud.Anchor anchor) {
        return anchor == ClientConfig.CookingHud.Anchor.TOP_RIGHT || anchor == ClientConfig.CookingHud.Anchor.BOTTOM_RIGHT;
    }

    static boolean bottom(ClientConfig.CookingHud.Anchor anchor) {
        return anchor == ClientConfig.CookingHud.Anchor.BOTTOM_LEFT || anchor == ClientConfig.CookingHud.Anchor.BOTTOM_RIGHT;
    }

    public static Position place(ClientConfig.RecipeHud config, int sw, int sh, int contentWidth, int contentHeight) {
        int width = Math.max(1, Math.min(contentWidth, sw - 6));
        int height = Math.max(1, Math.min(contentHeight, sh - 6));
        int x = right(config) ? sw - width - config.offsetX : config.offsetX;
        int y = bottom(config) ? sh - height - config.offsetY : config.offsetY;
        return new Position(clamp(x, 3, sw - width - 3), clamp(y, 3, sh - height - 3), width, height);
    }

    public static void move(ClientConfig.RecipeHud config, int sw, int sh, Position p, int x, int y) {
        x = clamp(x, 3, sw - p.width() - 3);
        y = clamp(y, 3, sh - p.height() - 3);
        config.offsetX = right(config) ? sw - p.width() - x : x;
        config.offsetY = bottom(config) ? sh - p.height() - y : y;
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }
}
