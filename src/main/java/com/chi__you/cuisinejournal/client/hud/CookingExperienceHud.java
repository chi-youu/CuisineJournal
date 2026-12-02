package com.chi__you.cuisinejournal.client.hud;

import com.chi__you.cuisinejournal.client.ClientJournalState;
import com.chi__you.cuisinejournal.client.journal.JournalText;
import com.chi__you.cuisinejournal.client.journal.JournalTheme;
import com.chi__you.cuisinejournal.client.journal.TrackingRows;
import com.chi__you.cuisinejournal.config.ClientConfig;
import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.network.JournalFeaturePackets.Slot;
import com.chi__you.cuisinejournal.network.JournalFeaturePackets.Tracked;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** The editor and in-world overlays use the same row measurements, drawing and placement. */
public final class CookingExperienceHud {
    private static long visibleUntilTick, lastKnownXp, clientTick;
    private static final ResourceLocation PIE = ResourceLocation.parse("minecraft:pumpkin_pie");
    private static final List<Tracked> SAMPLE = List.of(new Tracked(PIE, PIE,
            ResourceLocation.parse("minecraft:crafting"), 1, 1,
            List.of(sampleSlot("pumpkin"), sampleSlot("sugar"), sampleSlot("egg"))));
    private static final TrackingRows.Layout layout = new TrackingRows.Layout();

    private static Slot sampleSlot(String item) {
        return new Slot(List.of(ResourceLocation.parse("minecraft:" + item)), null, 1);
    }

    private CookingExperienceHud() {}

    public static void tick() {
        clientTick++;
        long xp = ClientJournalState.cookingXp();
        if (xp != lastKnownXp) {
            lastKnownXp = xp;
            visibleUntilTick = clientTick + ConfigManager.client().cookingHud.visibleTicks;
        }
    }

    public static void render(GuiGraphics g) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.options.hideGui || client.screen != null) return;
        var level = ConfigManager.client().cookingHud;
        var tracks = tracks();
        boolean showLevel = level.enabled && (!level.onlyWhileActive || clientTick <= visibleUntilTick);
        if (!showLevel && tracks.isEmpty()) return;
        JournalTheme.sync();
        Preview levelBox = showLevel ? renderLevel(g) : null;
        if (!tracks.isEmpty()) renderTracking(g, tracks, levelBox);
    }

    /** Position is in local HUD units; mouse coordinates are scaled GUI coordinates. */
    public record Preview(TrackingHudLayout.Position position, float scale) {
        public boolean contains(double mx, double my) {
            return mx >= (position.x() - 3) * scale && mx < (position.x() + position.width() + 3) * scale
                    && my >= (position.y() - 3) * scale && my < (position.y() + position.height() + 3) * scale;
        }
    }

    public static Preview renderTrackingPreview(GuiGraphics g) {
        return renderTrackingPreview(g, null);
    }

    public static Preview renderTrackingPreview(GuiGraphics g, Preview levelBox) {
        JournalTheme.sync();
        var tracks = tracks();
        return renderTracking(g, tracks.isEmpty() ? SAMPLE : tracks, levelBox);
    }

    public static Preview renderLevelPreview(GuiGraphics g) {
        JournalTheme.sync();
        return renderLevel(g);
    }

    private static List<Tracked> tracks() {
        var features = ClientJournalState.journalFeatures();
        return features == null ? List.of() : features.tracks();
    }

    private static Preview place(GuiGraphics g, ClientConfig.RecipeHud layout, int contentHeight) {
        return place(g, layout, Math.min(170, Math.max(80, g.guiWidth() / 3)), contentHeight, null);
    }

    private static Preview place(GuiGraphics g, ClientConfig.RecipeHud layout, int contentWidth, int contentHeight, Preview avoidAbove) {
        float scale = layout.scale;
        int sw = (int) (g.guiWidth() / scale), sh = (int) (g.guiHeight() / scale);
        var pos = TrackingHudLayout.place(layout, sw, sh, contentWidth, contentHeight);
        pos = avoidOverlap(pos, scale, sh, avoidAbove);
        return new Preview(pos, scale);
    }

    /** Push the tracker beneath the cooking level bar whenever both overlap on screen. */
    static TrackingHudLayout.Position avoidOverlap(TrackingHudLayout.Position pos, float scale, int sh, Preview avoidAbove) {
        if (avoidAbove == null) return pos;
        var a = avoidAbove.position();
        float as = avoidAbove.scale();
        double ax1 = (a.x() - 3) * as, ax2 = (a.x() + a.width() + 3) * as;
        double ay1 = (a.y() - 3) * as, ay2 = (a.y() + a.height() + 3) * as;
        double bx1 = (pos.x() - 3) * scale, bx2 = (pos.x() + pos.width() + 3) * scale;
        double by1 = (pos.y() - 3) * scale, by2 = (pos.y() + pos.height() + 3) * scale;
        if (bx1 >= ax2 || bx2 <= ax1 || by1 >= ay2 || by2 <= ay1) return pos;
        int pushedY = (int) Math.ceil((ay2 + 4) / scale) + 3;
        int maxY = Math.max(3, sh - pos.height() - 3);
        int clampedY = Math.min(pushedY, maxY);
        int availableHeight = Math.max(1, Math.min(pos.height(), sh - clampedY - 3));
        return new TrackingHudLayout.Position(pos.x(), clampedY, pos.width(), availableHeight);
    }

    /** Clip in screen coordinates before applying the local HUD transform, on both loaders. */
    private static void begin(GuiGraphics g, Preview preview) {
        var p = preview.position();
        float scale = preview.scale();
        g.enableScissor((int) Math.floor((p.x() - 3) * scale), (int) Math.floor((p.y() - 3) * scale),
                (int) Math.ceil((p.x() + p.width() + 3) * scale), (int) Math.ceil((p.y() + p.height() + 3) * scale));
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1F);
    }

    private static void end(GuiGraphics g) {
        g.pose().popPose();
        g.disableScissor();
    }

    private static Preview renderLevel(GuiGraphics g) {
        var preview = place(g, HudLayoutTarget.LEVEL.layout(), 15);
        var p = preview.position();
        begin(g, preview);
        try {
            background(g, p);
            var font = Minecraft.getInstance().font;
            var label = Component.translatable("cuisinejournal.overview.level").append(" " + ClientJournalState.cookingLevel());
            g.drawString(font, font.plainSubstrByWidth(label.getString(), p.width()), p.x(), p.y(), JournalTheme.TEXT, !JournalTheme.light());
            long needed = ClientJournalState.xpForCurrentLevel();
            JournalTheme.bar(g, p.x(), p.y() + 10, p.width(), 4,
                    needed <= 0 ? 1F : (float) ClientJournalState.xpIntoLevel() / needed, needed < 0);
        } finally {
            end(g);
        }
        return preview;
    }

    private static Preview renderTracking(GuiGraphics g, List<Tracked> tracks, Preview avoidAbove) {
        var config = ConfigManager.client().recipeHud;
        Font font = Minecraft.getInstance().font;
        double pixels = Minecraft.getInstance().getWindow().getGuiScale() * config.scale;
        var style = TrackingRows.Style.of(config, pixels);
        int maxWidth = Math.min(170, Math.max(96, g.guiWidth() / 3));
        int natural = 96;
        boolean sample = tracks == SAMPLE;
        for (var track : tracks) {
            var rows = sample ? com.chi__you.cuisinejournal.client.journal.TrackingTreeView.sampleRows(track)
                    : com.chi__you.cuisinejournal.client.journal.TrackingTreeView.rows(track);
            natural = Math.max(natural, TrackingRows.naturalWidth(font, style, track, rows, config));
        }
        int width = Math.min(maxWidth, natural);
        var trees = layout.measure(font, width, pixels, config, tracks, false, sample);
        var heading = layout.style().size(true, 0);
        var method = layout.style().size(false, 0);
        int height = (trees.size() - 1) * TrackingRows.SEPARATOR, remaining = 0;
        for (var tree : trees) {
            boolean hasMethod = tree.track().method() != null;
            height += heading.height() + (hasMethod ? method.height() : 0) + tree.height();
            remaining += 1 + (hasMethod ? 1 : 0) + tree.lines().size();
        }
        var preview = place(g, config, width, height, avoidAbove);
        var p = preview.position();
        begin(g, preview);
        try {
            background(g, p);
            int y = p.y();
            int bottom = y + p.height() - (height > p.height() ? 11 : 0);
            roots: for (var tree : trees) {
                if (y > p.y()) {
                    if (y + TrackingRows.SEPARATOR + heading.height() > bottom) break;
                    TrackingRows.separator(g, p.x(), y, width);
                    y += TrackingRows.SEPARATOR;
                }
                if (y + heading.height() > bottom) break;
                TrackingRows.root(g, font, tree.track(), true, heading, p.x(), y, width, config);
                y += heading.height();
                remaining--;
                if (tree.track().method() != null) {
                    if (y + method.height() > bottom) break;
                    TrackingRows.root(g, font, tree.track(), false, method, p.x(), y, width, config);
                    y += method.height();
                    remaining--;
                }
                for (var line : tree.lines()) {
                    if (y + line.height() > bottom) break roots;
                    TrackingRows.drawLine(g, font, line, p.x(), y, width, null, null);
                    y += line.height();
                    remaining--;
                }
            }
            if (remaining > 0) {
                String more = Component.translatable("cuisinejournal.overview.tracking_more", remaining).getString();
                g.drawString(font, font.plainSubstrByWidth(more, width), p.x(), y, JournalTheme.TEXT_DIM, false);
            }
        } finally {
            end(g);
        }
        return preview;
    }

    private static void background(GuiGraphics g, TrackingHudLayout.Position p) {
        int alpha = Math.max(0x50, Math.min(0xD0, (int) Math.round(Minecraft.getInstance().options.textBackgroundOpacity().get() * 255)));
        int fill = JournalTheme.withAlpha(JournalTheme.PANEL_BOTTOM, alpha);
        int border = JournalTheme.withAlpha(JournalTheme.light() ? JournalTheme.PANEL_BORDER : JournalTheme.LINE_HOVER, 0xCC);
        JournalTheme.floatingPanel(g, p.x() - 3, p.y() - 3, p.width() + 6, p.height() + 6, fill, border);
    }
}
