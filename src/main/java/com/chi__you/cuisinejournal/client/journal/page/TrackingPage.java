package com.chi__you.cuisinejournal.client.journal.page;

import com.chi__you.cuisinejournal.client.ClientJournalState;
import com.chi__you.cuisinejournal.client.journal.*;
import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.network.JournalFeaturePackets;
import com.chi__you.cuisinejournal.network.Network;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;

/** Dedicated sidebar destination sharing the same model and tree rows as the in-world tracker. */
public final class TrackingPage extends BasePage {
    private static final int HEADER = 19, LIST_TOP = HEADER + 5, CARD_GAP = 6, CARD_PAD = 6;
    private record Action(int left, int top, int right, int bottom, Runnable run) {
        boolean contains(double x, double y) { return x >= left && x < right && y >= top && y < bottom; }
    }

    private final TrackingRows.Layout layout = new TrackingRows.Layout();
    private final List<Action> actions = new ArrayList<>();
    private int scroll, maxScroll;
    private Component tooltip;
    private TrackingItemPicker picker;
    private JournalFeaturePackets.Tracked pickerTrack;

    @Override public String id() { return "tracking"; }
    @Override public Component title() { return Component.translatable("cuisinejournal.overview.tracking"); }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        actions.clear();
        tooltip = null;
        int ruleY = y + HEADER - 1;
        g.pose().pushPose();
        g.pose().translate(x, y + 2, 0);
        g.pose().scale(10F / 9F, 10F / 9F, 1F);
        g.drawString(font(), title().copy().withStyle(style -> style.withBold(true)), 0, 0, JournalTheme.TEXT_ACCENT, false);
        g.pose().popPose();
        int addHeight = 15;
        button(g, right() - 44, y, 44, addHeight, Component.translatable("cuisinejournal.tracking.add").getString(),
                1F, null, () -> screen.select(screen.page("collections")), mx, my, y);
        JournalTheme.divider(g, x, ruleY, width);

        var features = ClientJournalState.journalFeatures();
        var tracks = features == null ? List.<JournalFeaturePackets.Tracked>of() : features.tracks();
        if (picker != null && !tracks.contains(pickerTrack)) closePicker();
        var config = ConfigManager.client().recipeHud;
        int cols = width >= 300 ? 2 : 1;
        int cardWidth = cols == 2 ? (width - CARD_GAP) / 2 : width;
        int innerWidth = Math.max(40, cardWidth - CARD_PAD * 2);
        var trees = layout.measure(font(), innerWidth, Minecraft.getInstance().getWindow().getGuiScale(),
                config, tracks, true, false);
        var heading = layout.style().size(true, 0);
        var method = layout.style().size(false, 0);
        int dishRowHeight = Math.max(heading.height(), 14);

        int[] colY = new int[cols];
        int[] cardX = new int[trees.size()];
        int[] cardY = new int[trees.size()];
        int[] cardH = new int[trees.size()];
        for (int i = 0; i < trees.size(); i++) {
            var tree = trees.get(i);
            int col = cols == 2 && colY[1] < colY[0] ? 1 : 0;
            int h = CARD_PAD + dishRowHeight + 4 + (tree.track().method() == null ? 0 : method.height())
                    + tree.height() + CARD_PAD;
            cardX[i] = x + col * (cardWidth + CARD_GAP);
            cardY[i] = colY[col];
            cardH[i] = h;
            colY[col] += h + CARD_GAP;
        }
        int contentHeight = 0;
        for (int cy : colY) contentHeight = Math.max(contentHeight, Math.max(0, cy - CARD_GAP));

        int viewport = Math.max(1, height - LIST_TOP);
        maxScroll = Math.max(0, contentHeight - viewport);
        scroll = Math.min(scroll, maxScroll);
        int originY = y + LIST_TOP - scroll;
        TrackingRows.Controls controls = (bx, by, bw, bh, label, scale, hint, action) ->
                button(g, bx, by, bw, bh, label, scale, hint, action, mx, my, y + HEADER);

        g.enableScissor(x, y + HEADER, right(), bottom());
        if (trees.isEmpty()) {
            int cursor = originY;
            for (var line : font().split(Component.translatable("cuisinejournal.tracking.empty"), width)) {
                g.drawString(font(), line, x, cursor, JournalTheme.TEXT_DIM, false);
                cursor += 12;
            }
        }
        for (int i = 0; i < trees.size(); i++) {
            var tree = trees.get(i);
            var track = tree.track();
            int cx = cardX[i], cy = originY + cardY[i], ch = cardH[i];
            if (!visible(cy, ch)) continue;
            JournalTheme.box(g, cx, cy, cardWidth, ch, JournalTheme.CARD, JournalTheme.LINE);
            int ix = cx + CARD_PAD, cursor = cy + CARD_PAD;
            int controlsW = quantityControlsWidth(track);
            int titleWidth = Math.max(24, innerWidth - controlsW - 4);
            int titleY = cursor + (dishRowHeight - heading.height()) / 2;
            if (ClientJournalState.dish(track.dish()) != null) {
                Action link = hit(ix, cursor, titleWidth, dishRowHeight, y + HEADER, () -> open(track.dish()));
                if (picker == null && link.contains(mx, my)) JournalTheme.hoverRow(g, ix - 2, cursor, titleWidth + 2, dishRowHeight);
            }
            TrackingRows.root(g, font(), track, true, false, heading, ix, titleY, titleWidth, config);
            quantityControls(controls, track, ix + innerWidth - controlsW, cursor + (dishRowHeight - 13) / 2);
            cursor += dishRowHeight + 1;
            JournalTheme.divider(g, ix, cursor, innerWidth);
            cursor += 3;
            if (track.method() != null) {
                if (visible(cursor, method.height())) TrackingRows.root(g, font(), track, false, false, method, ix, cursor, innerWidth, config);
                cursor += method.height();
            }
            for (var line : tree.lines()) {
                if (visible(cursor, line.height()))
                    TrackingRows.drawLine(g, font(), line, ix, cursor, innerWidth, controls,
                            (row, ax, ay, aw, ah) -> openPicker(track, row, ax, ay, aw, ah));
                cursor += line.height();
            }
        }
        g.disableScissor();
        if (maxScroll > 0) {
            int thumb = Math.max(6, viewport * viewport / contentHeight);
            int top = y + LIST_TOP + (viewport - thumb) * scroll / maxScroll;
            JournalTheme.scrollbar(g, right() + 2, y + LIST_TOP, 2, viewport, top, thumb, false);
        }
        if (picker != null) {
            picker.layout(x, y, width, height);
            picker.render(g, mx, my, delta);
        } else if (tooltip != null) g.renderTooltip(font(), tooltip, mx, my);
    }

    private int quantityControlsWidth(JournalFeaturePackets.Tracked t) {
        int qtyW = Math.max(18, font().width(Integer.toString(t.target())) + 6);
        return 13 + 2 + qtyW + 2 + 13 + 3 + 13;
    }

    private void quantityControls(TrackingRows.Controls controls, JournalFeaturePackets.Tracked t, int left, int top) {
        String qtyText = Integer.toString(t.target());
        int qtyW = Math.max(18, font().width(qtyText) + 6);
        int cx = left;
        controls.button(cx, top, 13, 13, "−", 1F, null, () -> change(t, Math.max(1, t.target() - 1)));
        cx += 15;
        controls.button(cx, top, qtyW, 13, qtyText, 1F, null, () -> {
            screen.leavingForRecipeViewer(true);
            Minecraft.getInstance().setScreen(new TrackedQuantityScreen(screen, t));
        });
        cx += qtyW + 2;
        controls.button(cx, top, 13, 13, "+", 1F, null, () -> change(t, Math.min(4096, t.target() + 1)));
        cx += 16;
        controls.button(cx, top, 13, 13, "×", 1F, Component.translatable("cuisinejournal.overview.tracking_cancel"),
                () -> Network.toServer(new JournalFeaturePackets.Track(t.dish(), null, 0)));
    }

    private void button(GuiGraphics g, int bx, int by, int w, int h, String label, float scale, Component hint,
                        Runnable run, int mx, int my, int clipTop) {
        Action area = hit(bx, by, w, h, clipTop, run);
        boolean hover = picker == null && area.contains(mx, my);
        if (label.equals("▸") || label.equals("▾")) {
            TrackingRows.disclosure(g, bx, by, w, label.equals("▾"), hover);
            if (hover) tooltip = hint;
            return;
        }
        if (label.equals("⇄")) {
            TrackingRows.swapButton(g, bx, by, w, h, hover);
            if (hover) tooltip = hint;
            return;
        }
        if (label.equals("‹") || label.equals("›")) {
            if (hover) JournalTheme.rounded(g, bx, by, w, h, JournalTheme.hover(0x22));
            TrackingRows.text(g, font(), label, bx + (w - font().width(label) * scale) / 2F,
                    by + Math.round((h - 9 * scale) / 2F) + 1, hover ? JournalTheme.TEXT : JournalTheme.TEXT_ACCENT, scale);
            if (hover) tooltip = hint;
            return;
        }
        JournalTheme.button(g, bx, by, w, h, JournalTheme.Button.NORMAL, hover, false, true);
        int col = hover ? JournalTheme.TEXT : JournalTheme.TEXT_ACCENT;
        if (label.equals("−") || label.equals("+") || label.equals("×")) {
            int cx = bx + w / 2;
            int cy = by + h / 2;
            if (label.equals("−")) {
                g.fill(cx - 2, cy, cx + 3, cy + 1, col);
            } else if (label.equals("+")) {
                g.fill(cx - 2, cy, cx + 3, cy + 1, col);
                g.fill(cx, cy - 2, cx + 1, cy + 3, col);
            } else {
                for (int d = -2; d <= 2; d++) {
                    g.fill(cx + d, cy + d, cx + d + 1, cy + d + 1, col);
                    g.fill(cx + d, cy - d, cx + d + 1, cy - d + 1, col);
                }
            }
            if (hover) tooltip = hint;
            return;
        }
        String shown = TrackingRows.fit(font(), label, w - 2, scale);
        TrackingRows.text(g, font(), shown, bx + (w - font().width(shown) * scale) / 2F,
                by + Math.round((h - 7 * scale) / 2F), col, scale);
        if (hover) tooltip = hint;
    }

    private Action hit(int bx, int by, int w, int h, int clipTop, Runnable run) {
        Action action = new Action(Math.max(x, bx), Math.max(clipTop, by),
                Math.min(right(), bx + w), Math.min(bottom(), by + h), run);
        actions.add(action);
        return action;
    }

    private boolean visible(int top, int h) { return top + h > y + HEADER && top < bottom(); }

    private void change(JournalFeaturePackets.Tracked t, int value) {
        Network.toServer(new JournalFeaturePackets.Track(t.dish(), t.recipe(), value));
    }
    private void open(ResourceLocation dish) {
        if (screen.page("collections") instanceof CollectionsPage page && ClientJournalState.dish(dish) != null) {
            screen.jump(this, page);
            page.openFood(dish);
        }
    }

    private void openPicker(JournalFeaturePackets.Tracked track, TrackingTreeView.Row row, int ax, int ay, int aw, int ah) {
        pickerTrack = track;
        picker = new TrackingItemPicker(font(), row, ax, ay, aw, ah, item -> {
            TrackingTreeView.selectItem(row, item);
            closePicker();
        }, this::closePicker);
        picker.layout(x, y, width, height);
    }
    private void closePicker() { picker = null; pickerTrack = null; actions.clear(); }

    @Override public boolean blocksInput() { return picker != null; }
    @Override public boolean textInputFocused() { return picker != null; }
    @Override public boolean keyPressed(int key, int scan, int mods) { return picker != null && picker.key(key, scan, mods); }
    @Override public boolean charTyped(char ch, int mods) { return picker != null && picker.type(ch, mods); }
    @Override public void onHidden() { closePicker(); super.onHidden(); }
    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (picker != null && button == 0) picker.drag(my);
        return picker != null;
    }
    @Override public boolean mouseReleased(double mx, double my, int button) {
        if (picker != null && button == 0) picker.release();
        return picker != null;
    }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (picker != null) { picker.click(mx, my, button); return true; }
        if (button != 0) return false;
        for (Action action : actions) {
            if (action.contains(mx, my)) {
                actions.clear();
                action.run().run();
                return true;
            }
        }
        return false;
    }
    @Override public boolean mouseScrolled(double mx, double my, double delta) {
        if (picker != null) { picker.scroll(mx, my, delta); return true; }
        if (mx < x || mx >= right() || my < y + HEADER || my >= bottom()) return false;
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(delta * 24)));
        actions.clear();
        return true;
    }
}
