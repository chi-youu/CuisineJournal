package com.chi__you.cuisinejournal.client.journal;

import com.chi__you.cuisinejournal.config.ClientConfig;
import com.chi__you.cuisinejournal.network.JournalFeaturePackets.Tracked;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** Shared tree presentation. Direct materials use depth zero in both the journal and the HUD. */
public final class TrackingRows {
    /** Space taken by the rule between two tracked dishes. */
    public static final int SEPARATOR = 8;

    /** Height, icon edge and the scales of a row's text and count, all centred in the height. */
    public record Size(int height, int icon, float text, float count) {
        public int iconY() { return (height - icon) / 2; }
        public int textY() { return (height - Math.round(7 * text)) / 2; }
        public int countY() { return (height - Math.round(7 * count)) / 2; }
    }

    /**
     * Sizes for one drawing pass at {@code pixels} screen pixels per unit (GUI scale times any HUD scale).
     * Text keeps two or more screen pixels per font pixel, below which CJK glyphs lose strokes, and snaps
     * to whole screen pixels when that is within 5% of the setting. Icons follow the setting itself.
     */
    public static final class Style {
        private final float main, nested;
        private final int titleIcon, mainIcon, nestedIcon;

        private Style(float main, float nested, int titleIcon, int mainIcon, int nestedIcon) {
            this.main = main;
            this.nested = nested;
            this.titleIcon = titleIcon;
            this.mainIcon = mainIcon;
            this.nestedIcon = nestedIcon;
        }

        public static Style of(ClientConfig.RecipeHud config, double pixels) {
            return of(config.levelSizes, config.mainTextSize, config.nestedTextSize, pixels);
        }

        /** Without {@code ranked} every row takes the main size and the plain icon. */
        public static Style of(boolean ranked, int mainPercent, int nestedPercent, double pixels) {
            float main = scale(mainPercent / 100F, pixels);
            int mainIcon = edge(10, mainPercent);
            if (!ranked) return new Style(main, main, mainIcon, mainIcon, mainIcon);
            return new Style(main, scale(nestedPercent / 100F, pixels), edge(12, mainPercent), mainIcon, edge(10, nestedPercent));
        }

        static float scale(float wanted, double pixels) {
            double size = Math.max(wanted, 2 / pixels);
            double whole = Math.round(size * pixels) / pixels;
            return (float) (Math.abs(whole - size) <= 0.0501 ? whole : size);
        }

        private static int edge(int base, int percent) {
            return Math.max(6, Math.min(20, Math.round(base * percent / 100F)));
        }

        public Size size(boolean heading, int depth) {
            float text = depth == 0 ? main : nested;
            int icon = heading && depth == 0 ? titleIcon : icon(depth);
            return new Size(Math.max(icon, Math.round(8 * text)) + 2, icon, text, text);
        }

        /** Where a row's icon starts, {@code depth} levels in: each level steps past half its parent's icon. */
        public int left(int depth) {
            int offset = 0;
            for (int level = 0; level < depth; level++) offset += icon(level) / 2 + 5;
            return offset;
        }

        private int indent(int depth, int width) {
            // Keep the reference spacing wherever it fits. Compress each step evenly in a narrow HUD.
            int stepLimit = Math.max(2, (width - Math.min(48, width / 2)) / 5);
            return Math.min(left(depth), depth * stepLimit);
        }

        private int guide(int depth, int width) {
            int parent = indent(depth - 1, width), child = indent(depth, width);
            return parent + Math.min(icon(depth - 1) / 2 - 1, Math.max(0, child - parent - 2));
        }

        private int icon(int depth) {
            return depth == 0 ? mainIcon : nestedIcon;
        }

    }

    /** Per-view measurements. Query the model each frame so inventory changes and branch actions
     * replace the affected root even when the server's list of tracked dishes stays the same. */
    public static final class Layout {
        private final List<Tree> trees = new ArrayList<>();
        private Options options;
        private Style style;

        public Style style() { return style; }

        public List<Tree> measure(Font font, int width, double pixels, ClientConfig.RecipeHud c,
                                  List<Tracked> tracks, boolean interactive, boolean sample) {
            var next = new Options(font, Language.getInstance(), width, pixels, c.levelSizes,
                    c.mainTextSize, c.nestedTextSize, c.showToolIcons, c.showIngredientIcons, interactive);
            if (!next.equals(options)) {
                options = next;
                style = Style.of(c, pixels);
                trees.clear();
            }
            while (trees.size() > tracks.size()) trees.remove(trees.size() - 1);
            for (int i = 0; i < tracks.size(); i++) {
                var track = tracks.get(i);
                var rows = sample ? TrackingTreeView.sampleRows(track) : TrackingTreeView.rows(track);
                if (i < trees.size() && trees.get(i).track == track && trees.get(i).source == rows) continue;
                List<Line> lines = new ArrayList<>(rows.size());
                int height = 0;
                // In a reverse depth-first walk, a set bit means there is another sibling
                // at that depth. Ascending to its parent closes the deeper branches.
                int following = 0, nextDepth = 0;
                for (int j = rows.size() - 1; j >= 0; j--) {
                    var row = rows.get(j);
                    int depth = row.depth();
                    var line = measureLine(font, style, width, row, c, interactive, following, nextDepth > depth);
                    following = (following & ((1 << depth) - 1)) | (1 << depth);
                    nextDepth = depth;
                    lines.add(line);
                    height += line.height();
                }
                Collections.reverse(lines);
                Tree tree = new Tree(track, rows, List.copyOf(lines), height);
                if (i == trees.size()) trees.add(tree);
                else trees.set(i, tree);
            }
            return trees;
        }
    }

    private record Options(Font font, Language language, int width, double pixels, boolean ranked, int main,
                           int nested, boolean tools, boolean ingredients, boolean interactive) {}
    public record Tree(Tracked track, List<TrackingTreeView.Row> source, List<Line> lines, int height) {}
    public record Line(TrackingTreeView.Row row, Size size, int indent, int iconSpace, String value,
                       int valueWidth, int toggleWidth, int pickWidth, boolean wrapped, List<String> countLines,
                       Style style, int following, boolean children) {
        public int height() { return size.height() * (wrapped ? 1 + Math.max(1, countLines.size()) : 1); }
    }

    private static Line measureLine(Font font, Style style, int width, TrackingTreeView.Row row,
                                    ClientConfig.RecipeHud config, boolean interactive, int following, boolean children) {
        Size size = style.size(false, row.depth());
        int indent = style.indent(row.depth(), width);
        boolean method = row.methodRow();
        boolean icon = method ? config.showToolIcons && row.item() != null : config.showIngredientIcons;
        int iconSpace = icon ? size.icon() + 2 : 0;
        String value = method ? (interactive && row.total() > 1 ? (row.index() + 1) + "/" + row.total() : "")
                : row.supplied() + " / " + row.needed();
        int valueWidth = (int) Math.ceil(font.width(value) * size.count());
        if (method && !value.isEmpty()) valueWidth += 2 * pagerArrowWidth(size) + 4;
        int edge = disclosureEdge(size);
        int pick = interactive && !method && (row.slot().tag() != null || row.slot().items().size() > 1) ? switchWidth(edge) : 0;
        int toggle = interactive && !method && row.expandable() ? edge : 0;
        int controlsWidth = (pick > 0 ? 3 + pick : 0) + (toggle > 0 ? (pick > 0 ? 2 : 3) + toggle : 0);
        boolean wrap = !method && valueWidth > 0 && indent + iconSpace + controlsWidth + valueWidth + 30 * size.text() > width;
        List<String> counts = method ? List.of() : countLines(font, value, width, size.count());
        return new Line(row, size, indent, iconSpace, value, valueWidth, toggle, pick, wrap, counts, style, following, children);
    }

    /** Preserve both exact integers, including at high GUI scale in a narrow HUD. */
    private static List<String> countLines(Font font, String value, int width, float scale) {
        if (font.width(value) * scale <= width) return List.of(value);
        List<String> lines = new ArrayList<>();
        while (!value.isEmpty()) {
            String part = fit(font, value, width, scale);
            if (part.isEmpty()) part = value.substring(0, 1);
            if (part.length() < value.length() && part.lastIndexOf(' ') > 0)
                part = part.substring(0, part.lastIndexOf(' '));
            lines.add(part.stripTrailing());
            value = value.substring(part.length()).stripLeading();
        }
        return List.copyOf(lines);
    }

    private static int disclosureEdge(Size size) {
        return Math.max(7, Math.round(8 * size.text()));
    }

    private static int switchWidth(int edge) {
        return edge + 2;
    }

    private static int pagerArrowWidth(Size size) {
        return Math.max(9, Math.round(10 * size.text()));
    }

    /** Lightweight square button matched to the line's text height, with a crisp 5x3 / 3x5 triangle. */
    public static void disclosure(GuiGraphics g, int x, int y, int edge, boolean open, boolean hover) {
        int fill = hover ? JournalTheme.SURFACE_HIGH : JournalTheme.shade(0x18);
        int border = hover ? JournalTheme.LINE_HOVER : JournalTheme.LINE;
        JournalTheme.box(g, x, y, edge, edge, fill, border);
        int colour = hover ? JournalTheme.TEXT : JournalTheme.TEXT_ACCENT;
        g.pose().pushPose();
        g.pose().translate(x + edge / 2F, y + edge / 2F, 0);
        float scale = Math.min(1F, (edge - 2) / 6F);
        g.pose().scale(scale, scale, 1);
        g.pose().translate(open ? -2.5F : -1.5F, open ? -1.5F : -2.5F, 0);
        for (int i = 0; i < 3; i++) {
            if (open) g.fill(i, i, 5 - i, i + 1, colour);
            else g.fill(i, i, i + 1, 5 - i, colour);
        }
        g.pose().popPose();
    }

    /** Compact bidirectional swap glyph (⇄) beside replaceable ingredients, scaled cleanly inside its box. */
    public static void swapButton(GuiGraphics g, int x, int y, int w, int h, boolean hover) {
        int fill = hover ? JournalTheme.SURFACE_HIGH : JournalTheme.shade(0x18);
        int border = hover ? JournalTheme.LINE_HOVER : JournalTheme.LINE;
        JournalTheme.box(g, x, y, w, h, fill, border);
        int colour = hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM;
        float scale = Math.max(0.45F, Math.min(1F, Math.min(w - 3.5F, h - 3F) / 6F));
        g.pose().pushPose();
        g.pose().translate(x + w / 2F, y + h / 2F, 0);
        g.pose().scale(scale, scale, 1F);
        // Top arrow pointing right: ───▸
        g.fill(-3, -2, 2, -1, colour);
        g.fill(1, -3, 2, -2, colour);
        g.fill(2, -2, 3, -1, colour);
        g.fill(1, -1, 2, 0, colour);
        // Bottom arrow pointing left: ◂───
        g.fill(-2, 1, 3, 2, colour);
        g.fill(-2, 0, -1, 1, colour);
        g.fill(-3, 1, -2, 2, colour);
        g.fill(-2, 2, -1, 3, colour);
        g.pose().popPose();
    }

    public static Component tr(String key) { return Component.translatable("cuisinejournal.tracking.tree." + key); }

    @FunctionalInterface
    public interface Controls {
        void button(int x, int y, int width, int height, String label, float scale, Component hint, Runnable action);
    }

    @FunctionalInterface
    public interface PickerOpener {
        void open(TrackingTreeView.Row row, int anchorX, int anchorY, int anchorW, int anchorH);
    }

    private static void connectors(GuiGraphics g, Line line, int x, int y, int width) {
        int depth = line.row().depth(), bottom = y + line.height();
        int colour = JournalTheme.ACCENT_MUTED;
        for (int level = 1; level <= depth; level++) {
            boolean continues = (line.following() & (1 << level)) != 0;
            int guide = x + line.style().guide(level, width);
            if (level < depth) {
                if (continues) g.fill(guide, y, guide + 1, bottom, colour);
            } else if (line.row().methodRow()) {
                if (continues) g.fill(guide, y - 1, guide + 1, bottom, colour);
            } else {
                int middle = y + line.size().iconY() + line.size().icon() / 2 - 1;
                g.fill(guide, y - 1, guide + 1, continues ? bottom : middle + 1, colour);
                g.fill(guide + 1, middle, x + line.indent() - 1, middle + 1, colour);
            }
        }
        if (line.children()) {
            int guide = x + line.style().guide(depth + 1, width);
            int belowIcon = y + line.size().iconY() + line.size().icon();
            if (belowIcon < bottom - 1) g.fill(guide, belowIcon, guide + 1, bottom - 1, colour);
        }
    }

    /** Draw identical row data in both views. The read-only HUD omits all interactive controls. */
    public static void drawLine(GuiGraphics g, Font font, Line line, int x, int y, int width,
                                Controls controls, PickerOpener chooseItem) {
        var row = line.row();
        var size = line.size();
        int right = x + width, left = x + line.indent(), h = size.height();
        connectors(g, line, x, y, width);
        if (line.iconSpace() > 0) {
            ItemStack stack = row.methodRow() ? JournalText.station(row.item()) : JournalText.stackOf(row.item());
            if (!stack.isEmpty()) icon(g, stack, left, y + size.iconY(), size.icon());
            left += line.iconSpace();
        }
        int valueX = right - Math.min(width, line.valueWidth());
        int valueY = line.wrapped() ? y + h : y;
        int controlsWidth = (line.pickWidth() > 0 ? 3 + line.pickWidth() : 0)
                + (line.toggleWidth() > 0 ? (line.pickWidth() > 0 ? 2 : 3) + line.toggleWidth() : 0);
        int nameEnd = row.methodRow()
                ? (controls != null && !line.value().isEmpty() ? right - line.valueWidth() - 4 : right)
                : (line.wrapped() || line.value().isEmpty() ? right : valueX - 3);
        int room = Math.max(0, nameEnd - left - controlsWidth);
        String name;
        if (row.methodRow()) {
            name = (row.item() == null ? tr("unknown_method") : JournalText.method(row.item())).getString();
        } else if (row.selected() != null) {
            name = JournalText.nameOf(row.selected()).getString();
        } else if (row.slot().tag() == null && row.slot().items().size() > 1) {
            name = Component.translatable("cuisinejournal.tracking.tree.alternatives", row.slot().items().size()).getString();
        } else {
            name = JournalText.trackedIngredientName(row.slot().tag(), row.slot().items(), row.item()).getString();
        }
        String label = fit(font, name, room, size.text());
        int colour = row.methodRow() || row.complete() ? JournalTheme.TEXT_DIM : JournalTheme.DISCOVERY;
        text(g, font, Component.literal(label).withStyle(s -> s.withStrikethrough(row.complete())),
                left, y + size.textY(), colour, size.text());

        int cursorX = left + (int) Math.ceil(font.width(label) * size.text());
        if (controls != null && !row.methodRow()) {
            int edge = disclosureEdge(size);
            int by = y + (h - edge) / 2;
            if (line.pickWidth() > 0 && chooseItem != null) {
                cursorX += 3;
                int bx = cursorX, bw = line.pickWidth();
                controls.button(bx, by, bw, edge, "⇄", size.text(), tr("pick_hint"),
                        () -> chooseItem.open(row, bx, by, bw, edge));
                cursorX += bw;
            }
            if (line.toggleWidth() > 0) {
                cursorX += line.pickWidth() > 0 ? 2 : 3;
                String mark = row.expanded() ? "▾" : "▸";
                controls.button(cursorX, by, edge, edge, mark, size.text(),
                        tr(row.expanded() ? "collapse" : "expand"), () -> TrackingTreeView.toggle(row));
            }
        }
        if (line.value().isEmpty()) return;
        if (row.methodRow()) {
            if (controls == null) return;
            int arrow = pagerArrowWidth(size);
            int pagerX = Math.min(cursorX + 4, Math.max(left, right - line.valueWidth()));
            int numWidth = (int) Math.ceil(font.width(line.value()) * size.count());
            int pagerH = Math.max(9, Math.round(10 * size.text()));
            int pagerY = y + (h - pagerH) / 2;
            controls.button(pagerX, pagerY, arrow, pagerH, "‹", size.text(), tr("previous"), () -> TrackingTreeView.cycleRecipe(row, -1));
            text(g, font, line.value(), pagerX + arrow + 2, y + size.textY(), JournalTheme.TEXT_DIM, size.text());
            controls.button(pagerX + arrow + 2 + numWidth + 2, pagerY, arrow, pagerH, "›", size.text(), tr("next"), () -> TrackingTreeView.cycleRecipe(row, 1));
        } else {
            int colourCount = row.complete() ? JournalTheme.TEXT_GOOD : JournalTheme.TEXT_ACCENT;
            for (String part : line.countLines()) {
                text(g, font, part, right - font.width(part) * size.count(), valueY + size.countY(), colourCount, size.count());
                valueY += h;
            }
        }
    }

    /** Natural read-only HUD width needed to display a tracked tree without pushing counts far right. */
    public static int naturalWidth(Font font, Style style, Tracked track, List<TrackingTreeView.Row> rows,
                                   ClientConfig.RecipeHud config) {
        Size heading = style.size(true, 0);
        int max = (config.showDishIcons ? heading.icon() + 2 : 0)
                + (int) Math.ceil(font.width(JournalText.nameOf(track.dish()).getString() + " ×" + track.target()) * heading.text());
        if (track.method() != null) {
            Size method = style.size(false, 0);
            int mw = (config.showToolIcons ? method.icon() + 2 : 0)
                    + (int) Math.ceil(font.width(JournalText.method(track.method()).getString()) * method.text());
            max = Math.max(max, mw);
        }
        for (var row : rows) {
            Size size = style.size(false, row.depth());
            int indent = style.left(row.depth());
            boolean method = row.methodRow();
            boolean icon = method ? config.showToolIcons && row.item() != null : config.showIngredientIcons;
            int iconSpace = icon ? size.icon() + 2 : 0;
            String name;
            if (method) {
                name = (row.item() == null ? tr("unknown_method") : JournalText.method(row.item())).getString();
            } else if (row.selected() != null) {
                name = JournalText.nameOf(row.selected()).getString();
            } else if (row.slot().tag() == null && row.slot().items().size() > 1) {
                name = Component.translatable("cuisinejournal.tracking.tree.alternatives", row.slot().items().size()).getString();
            } else {
                name = JournalText.trackedIngredientName(row.slot().tag(), row.slot().items(), row.item()).getString();
            }
            int nameW = (int) Math.ceil(font.width(name) * size.text());
            int countW = method ? 0 : 12 + (int) Math.ceil(font.width(row.supplied() + " / " + row.needed()) * size.count());
            max = Math.max(max, indent + iconSpace + nameW + countW);
        }
        return max;
    }

    /** Root title and workstation precede the model's material rows. */
    public static void root(GuiGraphics g, Font font, Tracked track, boolean heading, Size size,
                            int x, int y, int width, ClientConfig.RecipeHud config) {
        root(g, font, track, heading, true, size, x, y, width, config);
    }

    public static void root(GuiGraphics g, Font font, Tracked track, boolean heading, boolean showQuantity, Size size,
                            int x, int y, int width, ClientConfig.RecipeHud config) {
        int right = x + width;
        if (heading ? config.showDishIcons : config.showToolIcons) {
            var stack = heading ? JournalText.stackOf(track.dish()) : JournalText.station(track.method());
            if (!stack.isEmpty()) {
                icon(g, stack, x, y + size.iconY(), size.icon());
                x += size.icon() + 2;
            }
        }
        String suffix = heading && showQuantity ? " ×" + track.target() : "";
        String name = (heading ? JournalText.nameOf(track.dish()) : JournalText.method(track.method())).getString();
        String label = fit(font, name, right - x - font.width(suffix) * size.text(), size.text()) + suffix;
        text(g, font, label, x, y + size.textY(), heading ? JournalTheme.TEXT_ACCENT : JournalTheme.TEXT_DIM, size.text());
    }

    private TrackingRows() { }

    /** The rule between two tracked dishes, inside the {@link #SEPARATOR} space starting at {@code y}. */
    public static void separator(GuiGraphics graphics, int x, int y, int width) {
        graphics.fill(x, y + 3, x + width, y + 4, JournalTheme.withAlpha(JournalTheme.TEXT, 0x40));
    }

    public static void icon(GuiGraphics graphics, ItemStack stack, int x, int y, int edge) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(edge / 16F, edge / 16F, 1F);
        graphics.renderFakeItem(stack, 0, 0);
        graphics.pose().popPose();
    }

    /** Unshadowed text at {@code scale}. */
    public static void text(GuiGraphics graphics, Font font, String text, float x, int y, int colour, float scale) {
        text(graphics, font, Component.literal(text), x, y, colour, scale);
    }

    public static void text(GuiGraphics graphics, Font font, Component text, float x, int y, int colour, float scale) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        if (scale != 1F) graphics.pose().scale(scale, scale, 1F);
        graphics.drawString(font, text, 0, 0, colour, false);
        graphics.pose().popPose();
    }

    /** {@code text} cut to {@code width} units at {@code scale}. */
    public static String fit(Font font, String text, float width, float scale) {
        return font.plainSubstrByWidth(text, Math.max(0, (int) (width / scale)));
    }
}
