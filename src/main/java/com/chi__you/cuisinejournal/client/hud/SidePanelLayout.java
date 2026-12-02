package com.chi__you.cuisinejournal.client.hud;

import com.chi__you.cuisinejournal.config.ClientConfig;

/** Container bounds are in GUI units. The panel position and configured offsets are in panel units. */
public final class SidePanelLayout {
    public record Box(int left, int top, int width, int height) {}
    public record Placement(TrackingHudLayout.Position position, float scale) {}

    private SidePanelLayout() {}

    public static Placement place(ClientConfig.SidePanelHud config, Box container, int sw, int sh, int width, int height) {
        float scale = Math.min(config.scale, Math.min(Math.max(1, sw) / (width + 6F), Math.max(1, sh) / (height + 7F)));
        int availableWidth = (int) (sw / scale);
        int availableHeight = (int) (sh / scale);
        boolean right = TrackingHudLayout.right(config.anchor);
        boolean bottom = TrackingHudLayout.bottom(config.anchor);
        int x = dockX(container, scale, right, width) + (right ? config.offsetX : -config.offsetX);
        int y = dockY(container, scale, bottom, height) + (bottom ? -config.offsetY : config.offsetY);
        var position = new TrackingHudLayout.Position(TrackingHudLayout.clamp(x, 3, availableWidth - width - 3),
                TrackingHudLayout.clamp(y, 3, availableHeight - height - 4), width, height);
        return new Placement(position, scale);
    }

    public static void move(ClientConfig.SidePanelHud config, Box container, Placement placement, int x, int y) {
        boolean right = TrackingHudLayout.right(config.anchor);
        boolean bottom = TrackingHudLayout.bottom(config.anchor);
        int dx = x - dockX(container, placement.scale(), right, placement.position().width());
        int dy = y - dockY(container, placement.scale(), bottom, placement.position().height());
        config.offsetX = TrackingHudLayout.clamp(right ? dx : -dx, -8192, 8192);
        config.offsetY = TrackingHudLayout.clamp(bottom ? -dy : dy, -8192, 8192);
    }

    private static int dockX(Box container, float scale, boolean right, int width) {
        return right ? Math.round((container.left() + container.width()) / scale) : Math.round(container.left() / scale) - width;
    }

    private static int dockY(Box container, float scale, boolean bottom, int height) {
        return bottom ? Math.round((container.top() + container.height()) / scale) - height : Math.round(container.top() / scale);
    }
}
