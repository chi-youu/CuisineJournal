package com.chi__you.cuisinejournal.client.hud;

import com.chi__you.cuisinejournal.client.journal.TrackingRows;
import com.chi__you.cuisinejournal.config.ClientConfig;
import com.chi__you.cuisinejournal.config.ConfigManager;

public final class HudLayoutGeometryTest {
    private static int checks;

    public static void main(String[] args) {
        for (var anchor : ClientConfig.CookingHud.Anchor.values()) {
            for (float scale : new float[]{0.5F, 1F, 1.37F, 3F}) {
                for (int[] screen : new int[][]{{320, 240}, {480, 270}, {960, 540}}) {
                    checkGeometry(anchor, scale, screen[0], screen[1]);
                }
            }
        }
        checkReset();
        checkToolbar();
        var style = TrackingRows.Style.of(true, 120, 70, 4);
        check(style.size(false, 0).height() > style.size(false, 1).height(), "depth controls row height");
        check(style.size(false, 1).text() == style.size(false, 1).count(), "count follows its own row");
        var uniform = TrackingRows.Style.of(false, 120, 70, 4);
        check(uniform.size(true, 0).equals(uniform.size(false, 1)), "uniform sizes ignore depth");
        System.out.println("HudLayoutGeometryTest: " + checks + " checks passed");
    }

    private static void checkGeometry(ClientConfig.CookingHud.Anchor anchor, float scale, int width, int height) {
        var recipe = new ClientConfig.RecipeHud();
        recipe.anchor = anchor;
        int sw = (int) (width / scale), sh = (int) (height / scale);
        var p = TrackingHudLayout.place(recipe, sw, sh, 170, 1200);
        check(p.x() >= 3 && p.y() >= 3 && p.x() + p.width() + 3 <= sw && p.y() + p.height() + 3 <= sh,
                "oversized tracker remains in view");
        var preview = new CookingExperienceHud.Preview(p, scale);
        check(preview.contains((p.x() - 3) * scale, p.y() * scale)
                && !preview.contains((p.x() + p.width() + 3) * scale, p.y() * scale), "scaled hit edges");
        TrackingHudLayout.move(recipe, sw, sh, p, 9, 12);
        var moved = TrackingHudLayout.place(recipe, sw, sh, 170, 1200);
        check(moved.x() == Math.min(9, sw - p.width() - 3) && moved.y() == Math.min(12, sh - p.height() - 3),
                "tracker drag inverts the current anchor");

        var side = new ClientConfig.SidePanelHud();
        side.anchor = anchor;
        side.scale = scale;
        var box = new SidePanelLayout.Box((width - 176) / 2, (height - 166) / 2, 176, 166);
        var placement = SidePanelLayout.place(side, box, width, height, 130, 112);
        var rect = placement.position();
        float actual = placement.scale();
        check(rect.x() >= 3 && rect.y() >= 3 && (rect.x() + 133) * actual <= width + 0.001F
                && (rect.y() + 116) * actual <= height + 0.001F, "side panel fits at effective scale");
        SidePanelLayout.move(side, box, placement, 3, 3);
        var dragged = SidePanelLayout.place(side, box, width, height, 130, 112);
        check(dragged.position().x() == 3 && dragged.position().y() == 3, "container-relative drag round trip");
    }

    private static void checkToolbar() {
        for (int[] screen : new int[][]{{320, 120}, {320, 240}, {639, 373}, {960, 540}}) {
            int w = screen[0], h = screen[1];
            var closed = HudEditorToolbar.place(w, h, false);
            var open = HudEditorToolbar.place(w, h, true);
            check(closed.styleRows() == 0 && open.styleRows() == (h == 120 ? 1 : 3), "style controls fit available height");
            check(closed.baseRows() == (w >= 406 ? 1 : 2), "inspector collapses to one row on wide windows");
            for (var bar : new HudEditorToolbar[]{closed, open}) {
                var top = bar.targetBar();
                var bot = bar.inspectorBar();
                int topRight = top.left() + top.width(), topBottom = top.top() + top.height();
                int botRight = bot.left() + bot.width(), botBottom = bot.top() + bot.height();
                check(top.left() >= 8 && Math.abs(w - topRight - top.left()) <= 1 && top.top() == 8,
                        "target switcher stays centred at top edge");
                check(bot.left() >= 8 && Math.abs(w - botRight - bot.left()) <= 1 && h - botBottom == 8,
                        "inspector stays centred at bottom edge");
                check(topBottom < bot.top(), "top target switcher and bottom inspector never collide");
                check(bar.contains(top.left(), top.top()) && bar.contains(botRight - 1, botBottom - 1)
                        && !bar.contains(bot.left() - 1, bot.top()) && !bar.contains(w / 2.0, topBottom + 1),
                        "canvas remains interactive between the split bars");
                check(bar.inspectorRow(0) > bot.top()
                        && bar.inspectorRow(bar.styleRows() + bar.baseRows() - 1) + HudEditorToolbar.CONTROL_HEIGHT < botBottom,
                        "inspector control rows stay within the border");
            }
            check(closed.inspectorRow(0) == open.inspectorRow(open.styleRows()),
                    "opening appearance preserves bottom control positions");
        }
        var levelPos = new TrackingHudLayout.Position(4, 4, 140, 15);
        var trackPos = new TrackingHudLayout.Position(4, 4, 140, 60);
        var pushed = CookingExperienceHud.avoidOverlap(trackPos, 1F, 270, new CookingExperienceHud.Preview(levelPos, 1F));
        check(pushed.y() >= levelPos.y() + levelPos.height() + 6, "tracker shifts below cooking level when overlapping");
        var farPos = new TrackingHudLayout.Position(260, 4, 140, 60);
        var untouched = CookingExperienceHud.avoidOverlap(farPos, 1F, 270, new CookingExperienceHud.Preview(levelPos, 1F));
        check(untouched.y() == 4, "non-overlapping tracker keeps its configured position");
    }

    private static void checkReset() {
        var config = ConfigManager.client();
        var oldRecipe = config.recipeHud;
        var oldLevel = config.cookingHud;
        var oldPanel = config.sidePanelHud;
        try {
            config.recipeHud = new ClientConfig.RecipeHud();
            config.cookingHud = new ClientConfig.CookingHud();
            config.sidePanelHud = new ClientConfig.SidePanelHud();
            config.recipeHud.showIngredientIcons = false;
            HudLayoutTarget.LEVEL.scale(2F);
            HudLayoutTarget.SIDE_PANEL.offsetX(-17);
            for (var target : HudLayoutTarget.values()) {
                target.anchor(ClientConfig.CookingHud.Anchor.BOTTOM_LEFT);
                target.offsetY(37);
                target.resetLayout();
                var value = target.layout();
                boolean panel = target == HudLayoutTarget.SIDE_PANEL;
                check(value.anchor == (panel ? ClientConfig.CookingHud.Anchor.TOP_RIGHT
                        : ClientConfig.CookingHud.Anchor.TOP_LEFT), "per-target reset anchor");
                check(value.offsetX == (panel ? 6 : 4) && value.offsetY == (panel ? 0 : 4) && value.scale == 1F,
                        "per-target reset offset and scale");
                if (target == HudLayoutTarget.TRACKING) {
                    check(config.cookingHud.scale == 2F && config.sidePanelHud.offsetX == -17, "independent settings");
                }
            }
            check(!config.recipeHud.showIngredientIcons && !config.cookingHud.enabled, "position reset preserves appearance and visibility");
        } finally {
            config.recipeHud = oldRecipe;
            config.cookingHud = oldLevel;
            config.sidePanelHud = oldPanel;
        }
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
        checks++;
    }
}
