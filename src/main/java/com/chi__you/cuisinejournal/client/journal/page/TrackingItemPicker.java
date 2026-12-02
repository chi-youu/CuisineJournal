package com.chi__you.cuisinejournal.client.journal.page;

import com.chi__you.cuisinejournal.client.journal.JournalSearchField;
import com.chi__you.cuisinejournal.client.journal.JournalText;
import com.chi__you.cuisinejournal.client.journal.JournalTheme;
import com.chi__you.cuisinejournal.client.journal.TrackingRows;
import com.chi__you.cuisinejournal.client.journal.TrackingTreeView.Row;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Anchored icon-grid popover opened right next to a replaceable ingredient's swap button. */
final class TrackingItemPicker {
    private static final int CELL = 18, GAP = 2, STEP = CELL + GAP, PAD = 5, MAX_COLS = 7, MAX_ROWS = 4;
    private static final int BAR_HEIGHT = 14, SCROLL_SPACE = 6;

    private record Option(ResourceLocation id, String name, String search) {
        static Option of(ResourceLocation id) {
            String name = JournalText.nameOf(id).getString();
            return new Option(id, name, (name + " " + id).toLowerCase(Locale.ROOT));
        }
    }

    private final Font font;
    private final EditBox search;
    private final Row row;
    private final Consumer<ResourceLocation> select;
    private final Runnable close;
    private final List<Option> options;
    private final boolean showSearch;
    private List<Option> results;
    private int anchorX, anchorY, anchorW, anchorH;
    private int x, y, w, h, cols, visibleRows, firstRow, anyWidth;
    private boolean draggingBar;

    TrackingItemPicker(Font font, Row row, int anchorX, int anchorY, int anchorW, int anchorH,
                       Consumer<ResourceLocation> select, Runnable close) {
        this.font = font;
        this.row = row;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorW = anchorW;
        this.anchorH = anchorH;
        this.select = select;
        this.close = close;
        options = row.slot().items().stream().distinct().map(Option::of).toList();
        results = options;
        showSearch = options.size() > MAX_COLS;
        Component hint = TrackingRows.tr("search");
        search = new EditBox(font, 0, 0, 80, BAR_HEIGHT, hint);
        search.setHint(hint);
        search.setMaxLength(128);
        search.setFocused(showSearch);
        search.setResponder(query -> {
            String needle = query.strip().toLowerCase(Locale.ROOT);
            results = needle.isEmpty() ? options : options.stream().filter(o -> o.search.contains(needle)).toList();
            firstRow = 0;
        });
    }

    void layout(int left, int top, int width, int height) {
        anyWidth = Math.max(30, font.width(TrackingRows.tr("any_short")) + 10);
        int maxCols = Math.max(2, Math.min(MAX_COLS, (width - 2 * PAD - SCROLL_SPACE) / STEP));
        cols = showSearch ? maxCols : Math.max(2, Math.min(maxCols, options.size()));
        int totalRows = totalRows();
        visibleRows = Math.max(1, Math.min(MAX_ROWS, totalRows));
        boolean needScroll = totalRows > visibleRows;
        int gridW = cols * CELL + (cols - 1) * GAP;
        int minW = showSearch ? anyWidth + 64 : anyWidth + 24;
        w = Math.min(width, Math.max(minW, gridW + 2 * PAD + (needScroll ? SCROLL_SPACE : 0)));
        int gridH = visibleRows * CELL + (visibleRows - 1) * GAP;
        h = Math.min(height, PAD + BAR_HEIGHT + 4 + gridH + PAD);
        visibleRows = Math.max(1, (h - PAD * 2 - BAR_HEIGHT - 4 + GAP) / STEP);
        firstRow = Math.min(firstRow, maxFirstRow());

        int px = anchorX;
        if (px + w > left + width) px = left + width - w;
        if (px < left) px = left;
        int py = anchorY + anchorH + 3;
        if (py + h > top + height) py = anchorY - h - 3;
        if (py < top) py = top;
        x = px;
        y = py;

        if (showSearch) {
            int sx = x + PAD + anyWidth + 4;
            int sw = Math.max(24, x + w - PAD - sx);
            JournalSearchField.bounds(search, sx, y + PAD, sw, BAR_HEIGHT);
        }
    }

    private int totalRows() { return Math.max(1, (results.size() + cols - 1) / Math.max(1, cols)); }
    private int maxFirstRow() { return Math.max(0, totalRows() - visibleRows); }
    private int gridX() { return x + PAD; }
    private int gridY() { return y + PAD + BAR_HEIGHT + 4; }
    private int gridHeight() { return visibleRows * CELL + (visibleRows - 1) * GAP; }
    private boolean inside(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    void render(GuiGraphics g, int mx, int my, float delta) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 260);
        JournalTheme.panel(g, x, y, w, h);

        int barY = y + PAD;
        boolean anySelected = row.selected() == null;
        boolean anyHover = mx >= x + PAD && mx < x + PAD + anyWidth && my >= barY && my < barY + BAR_HEIGHT;
        if (anySelected) {
            JournalTheme.box(g, x + PAD, barY, anyWidth, BAR_HEIGHT, JournalTheme.accent(0x2A), JournalTheme.TEXT_ACCENT);
        } else {
            JournalTheme.button(g, x + PAD, barY, anyWidth, BAR_HEIGHT, JournalTheme.Button.NORMAL, anyHover, false, true);
        }
        Component anyLabel = TrackingRows.tr("any_short");
        int anyColor = anySelected ? JournalTheme.TEXT_ACCENT : anyHover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM;
        g.drawString(font, anyLabel, x + PAD + (anyWidth - font.width(anyLabel)) / 2,
                barY + (BAR_HEIGHT - font.lineHeight) / 2 + 1, anyColor, false);

        if (showSearch) {
            int sx = x + PAD + anyWidth + 4;
            int sw = Math.max(24, x + w - PAD - sx);
            JournalSearchField.render(g, font, search, sx, barY, sw, BAR_HEIGHT,
                    TrackingRows.tr("search"), mx, my, delta);
        }

        int gx = gridX(), gy = gridY(), gh = gridHeight();
        Option hovered = null;
        if (results.isEmpty()) {
            g.drawString(font, TrackingRows.tr("no_matches"), gx + 2, gy + 4, JournalTheme.TEXT_DIM, false);
        } else {
            int startIndex = firstRow * cols;
            int endIndex = Math.min(results.size(), startIndex + visibleRows * cols);
            for (int i = startIndex; i < endIndex; i++) {
                Option item = results.get(i);
                int rel = i - startIndex;
                int cx = gx + (rel % cols) * STEP;
                int cy = gy + (rel / cols) * STEP;
                boolean selected = item.id.equals(row.selected());
                boolean over = mx >= cx && mx < cx + CELL && my >= cy && my < cy + CELL;
                int fill = selected ? JournalTheme.accent(0x28) : over ? JournalTheme.SURFACE_HIGH : JournalTheme.WELL;
                int border = selected ? JournalTheme.TEXT_ACCENT : over ? JournalTheme.LINE_HOVER : JournalTheme.LINE;
                JournalTheme.box(g, cx, cy, CELL, CELL, fill, border);
                TrackingRows.icon(g, JournalText.stackOf(item.id), cx + 2, cy + 2, 14);
                if (over) hovered = item;
            }
        }

        int limit = maxFirstRow();
        if (limit > 0) {
            int thumb = thumbHeight();
            int start = gy + (gh - thumb) * firstRow / limit;
            JournalTheme.scrollbar(g, x + w - PAD - 2, gy, 3, gh, start, thumb, draggingBar);
        }

        if (hovered != null) {
            g.renderTooltip(font, Component.literal(hovered.name), mx, my);
        } else if (anyHover) {
            g.renderTooltip(font, TrackingRows.tr("any"), mx, my);
        }
        g.pose().popPose();
    }

    void click(double mx, double my, int button) {
        if (button != 0) return;
        if (!inside(mx, my)) {
            close.run();
            return;
        }
        int barY = y + PAD;
        if (mx >= x + PAD && mx < x + PAD + anyWidth && my >= barY && my < barY + BAR_HEIGHT) {
            select.accept(null);
            return;
        }
        if (showSearch) {
            int sx = x + PAD + anyWidth + 4;
            int sw = Math.max(24, x + w - PAD - sx);
            if (JournalSearchField.click(search, mx, my, button, sx, barY, sw, BAR_HEIGHT)) return;
        }
        int gx = gridX(), gy = gridY(), gh = gridHeight();
        if (my < gy || my >= gy + gh) return;
        if (maxFirstRow() > 0 && mx >= x + w - PAD - 5) {
            draggingBar = true;
            drag(my);
            return;
        }
        int col = (int) ((mx - gx) / STEP);
        int rowIdx = (int) ((my - gy) / STEP);
        if (col < 0 || col >= cols || rowIdx < 0 || rowIdx >= visibleRows) return;
        if (mx - gx - col * STEP >= CELL || my - gy - rowIdx * STEP >= CELL) return;
        int index = (firstRow + rowIdx) * cols + col;
        if (index < results.size()) select.accept(results.get(index).id);
    }

    private int thumbHeight() {
        int gh = gridHeight();
        return Math.max(8, gh * visibleRows / Math.max(1, totalRows()));
    }

    void drag(double my) {
        int limit = maxFirstRow();
        if (draggingBar && limit > 0) {
            int gh = gridHeight(), thumb = thumbHeight();
            firstRow = Math.max(0, Math.min(limit, (int) Math.round((my - gridY() - thumb / 2.0) * limit
                    / Math.max(1, gh - thumb))));
        }
    }

    void release() { draggingBar = false; }

    void scroll(double mx, double my, double delta) {
        if (inside(mx, my)) firstRow = Math.max(0, Math.min(maxFirstRow(), firstRow - (int) Math.signum(delta)));
    }

    boolean key(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) close.run();
        else if (showSearch && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && results.size() == 1)
            select.accept(results.get(0).id);
        else if (showSearch) search.keyPressed(key, scan, mods);
        return true;
    }

    boolean type(char ch, int mods) { return showSearch && search.charTyped(ch, mods); }
}
