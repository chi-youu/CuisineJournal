package com.chi__you.cuisinejournal.client.hud;

import com.chi__you.cuisinejournal.config.ClientConfig;
import com.chi__you.cuisinejournal.config.ConfigManager;

/** Layout editor targets. Visibility, appearance and XP timers are independent of these setters. */
public enum HudLayoutTarget {
    TRACKING, LEVEL, SIDE_PANEL;

    public ClientConfig.RecipeHud layout() {
        return layout(ConfigManager.client());
    }

    private ClientConfig.RecipeHud layout(ClientConfig config) {
        if (this == TRACKING) return config.recipeHud;
        var result = new ClientConfig.RecipeHud();
        if (this == LEVEL) {
            var level = config.cookingHud;
            result.anchor = level.anchor;
            result.offsetX = level.offsetX;
            result.offsetY = level.offsetY;
            result.scale = level.scale;
        } else {
            var panel = config.sidePanelHud;
            result.anchor = panel.anchor;
            result.offsetX = panel.offsetX;
            result.offsetY = panel.offsetY;
            result.scale = panel.scale;
        }
        return result;
    }

    public void scale(float value) {
        if (!Float.isFinite(value)) return;
        float scale = Math.max(0.5F, Math.min(3F, value));
        var config = ConfigManager.client();
        switch (this) {
            case TRACKING -> config.recipeHud.scale = scale;
            case LEVEL -> config.cookingHud.scale = scale;
            case SIDE_PANEL -> config.sidePanelHud.scale = scale;
        }
    }

    public void offsetX(int value) {
        int offset = TrackingHudLayout.clamp(value, this == TRACKING ? 0 : -8192, 8192);
        var config = ConfigManager.client();
        switch (this) {
            case TRACKING -> config.recipeHud.offsetX = offset;
            case LEVEL -> config.cookingHud.offsetX = offset;
            case SIDE_PANEL -> config.sidePanelHud.offsetX = offset;
        }
    }

    public void offsetY(int value) {
        int offset = TrackingHudLayout.clamp(value, this == TRACKING ? 0 : -8192, 8192);
        var config = ConfigManager.client();
        switch (this) {
            case TRACKING -> config.recipeHud.offsetY = offset;
            case LEVEL -> config.cookingHud.offsetY = offset;
            case SIDE_PANEL -> config.sidePanelHud.offsetY = offset;
        }
    }

    public void anchor(ClientConfig.CookingHud.Anchor anchor) {
        var config = ConfigManager.client();
        switch (this) {
            case TRACKING -> config.recipeHud.anchor = anchor;
            case LEVEL -> config.cookingHud.anchor = anchor;
            case SIDE_PANEL -> config.sidePanelHud.anchor = anchor;
        }
    }

    public void move(int sw, int sh, TrackingHudLayout.Position position, int x, int y) {
        var config = layout();
        TrackingHudLayout.move(config, sw, sh, position, x, y);
        offsetX(config.offsetX);
        offsetY(config.offsetY);
    }

    public void resetPosition() {
        var defaults = layout(new ClientConfig());
        anchor(defaults.anchor);
        offsetX(defaults.offsetX);
        offsetY(defaults.offsetY);
    }

    public void resetLayout() {
        resetPosition();
        scale(1F);
    }
}
