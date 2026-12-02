package com.chi__you.cuisinejournal.client.hud;

/**
 * Split HUD editor chrome: a compact top-centred target switcher and a bottom-centred
 * inspector bar (single row on wide windows, two rows on narrow windows) with an upward
 * style drawer when tracker appearance is expanded.
 */
public record HudEditorToolbar(Box targetBar, Box inspectorBar, int baseRows, int styleRows) {
    public static final int PAD = 4, CONTROL_HEIGHT = 16, PITCH = 19;
    private static final int EDGE = 8, MAX_TARGET_WIDTH = 276, MAX_INSPECTOR_WIDTH = 480, SINGLE_ROW_MIN = 390;

    public record Box(int left, int top, int width, int height) {
        public boolean contains(double x, double y) {
            return x >= left && x < left + width && y >= top && y < top + height;
        }
    }

    public static HudEditorToolbar place(int screenWidth, int screenHeight, boolean showStyle) {
        int targetW = Math.min(MAX_TARGET_WIDTH, Math.max(120, screenWidth - 2 * EDGE));
        int targetH = 2 * PAD + CONTROL_HEIGHT;
        Box target = new Box((screenWidth - targetW) / 2, EDGE, targetW, targetH);

        int inspectorW = Math.min(MAX_INSPECTOR_WIDTH, Math.max(120, screenWidth - 2 * EDGE));
        int baseRows = inspectorW >= SINGLE_ROW_MIN ? 1 : 2;
        int baseH = 2 * PAD + (baseRows - 1) * PITCH + CONTROL_HEIGHT;
        int roomBelowTarget = screenHeight - 2 * EDGE - targetH - EDGE;
        int styleRows = !showStyle ? 0 : roomBelowTarget >= baseH + 3 * PITCH ? 3 : 1;
        int inspectorH = baseH + styleRows * PITCH;
        Box inspector = new Box((screenWidth - inspectorW) / 2, screenHeight - EDGE - inspectorH, inspectorW, inspectorH);
        return new HudEditorToolbar(target, inspector, baseRows, styleRows);
    }

    public int targetRow() {
        return targetBar.top() + PAD;
    }

    public int inspectorRow(int index) {
        return inspectorBar.top() + PAD + index * PITCH;
    }

    public boolean contains(double x, double y) {
        return targetBar.contains(x, y) || inspectorBar.contains(x, y);
    }
}
