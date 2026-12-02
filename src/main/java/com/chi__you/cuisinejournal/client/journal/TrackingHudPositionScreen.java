package com.chi__you.cuisinejournal.client.journal;

import com.chi__you.cuisinejournal.client.hud.CookingExperienceHud;
import com.chi__you.cuisinejournal.client.hud.HudEditorToolbar;
import com.chi__you.cuisinejournal.client.hud.HudLayoutTarget;
import com.chi__you.cuisinejournal.client.hud.SidePanelLayout;
import com.chi__you.cuisinejournal.config.ClientConfig;
import com.chi__you.cuisinejournal.config.ConfigManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** A full-window canvas. Only the controls move when docking or paging the inspector. */
public final class TrackingHudPositionScreen extends Screen {
    private static final int PAD = HudEditorToolbar.PAD, HEIGHT = HudEditorToolbar.CONTROL_HEIGHT;
    private final Screen parent;
    private HudLayoutTarget selected;
    private boolean styleOpen, rebuild;
    private int stylePage;
    private HudEditorToolbar toolbar;
    private final List<AbstractWidget> controls = new ArrayList<>();
    private final List<NumberField> numbers = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private record Label(Component text, int x, int y, int width, boolean enabled) {}

    private CookingExperienceHud.Preview tracking, level, side, grabbed;
    private double grabX, grabY;
    private ReferenceChest chest;
    private SidePanelLayout.Box container;

    public TrackingHudPositionScreen(Screen parent) {
        this(parent, HudLayoutTarget.TRACKING);
    }

    public TrackingHudPositionScreen(Screen parent, HudLayoutTarget selected) {
        super(tr("title"));
        this.parent = parent;
        this.selected = selected;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("cuisinejournal.hud_preview." + key, args);
    }

    @Override
    protected void init() {
        commitNumbers();
        controls.clear();
        numbers.clear();
        labels.clear();
        grabbed = null;
        rebuild = false;
        boolean tracker = selected == HudLayoutTarget.TRACKING;
        toolbar = HudEditorToolbar.place(width, height, tracker && styleOpen);

        // Top centred capsule: target switcher only, cleanly separated from bottom controls.
        var topBar = toolbar.targetBar();
        int tx = topBar.left() + PAD, tw = topBar.width() - 2 * PAD, ty = toolbar.targetRow();
        var targets = HudLayoutTarget.values();
        int tabSpace = tw - (targets.length - 1) * PAD;
        for (int i = 0; i < targets.length; i++) {
            var target = targets[i];
            int start = tx + i * PAD + tabSpace * i / targets.length;
            int tabWidth = tabSpace * (i + 1) / targets.length - tabSpace * i / targets.length;
            var tab = button(start, ty, tabWidth, tr("target." + target.name().toLowerCase(Locale.ROOT)), () -> choose(target));
            tab.selectedTab = selected == target;
            tab.setTooltip(Tooltip.create(tr("target_hint", tab.getMessage())));
        }

        // Bottom centred inspector: single row on wide windows, two rows on narrow windows.
        var botBar = toolbar.inspectorBar();
        int x = botBar.left() + PAD, w = botBar.width() - 2 * PAD;
        int baseStart = toolbar.styleRows();
        var anchor = selected.layout().anchor;
        var anchorLabel = tr((selected == HudLayoutTarget.SIDE_PANEL ? "container." : "anchor.")
                + anchor.name().toLowerCase(Locale.ROOT));
        int min = tracker ? 0 : -8192;
        int doneWidth = Math.min(44, w / 7), resetWidth = Math.min(54, w / 6);

        if (toolbar.baseRows() == 1) {
            int y = toolbar.inspectorRow(baseStart);
            int rightEdge = x + w;
            add(new ToolButton(rightEdge - doneWidth, y, doneWidth, Component.translatable("gui.done"),
                    JournalTheme.Button.PRIMARY, this::onClose));
            rightEdge -= doneWidth + PAD;
            button(rightEdge - resetWidth, y, resetWidth, tr("reset"), () -> { selected.resetLayout(); rebuild = true; })
                    .setTooltip(Tooltip.create(tr("reset_hint")));
            rightEdge -= resetWidth + PAD + 3;
            if (tracker) {
                var caption = tr("style", styleOpen ? "▴" : "▾");
                int styleWidth = Math.min(62, font.width(caption) + 10);
                button(rightEdge - styleWidth, y, styleWidth, caption, () -> {
                    styleOpen = !styleOpen;
                    stylePage = 0;
                    rebuild = true;
                });
                rightEdge -= styleWidth + PAD;
            }
            int anchorWidth = Math.min(82, font.width(anchorLabel) + 10);
            button(x, y, anchorWidth, anchorLabel, () -> {
                var anchors = ClientConfig.CookingHud.Anchor.values();
                selected.anchor(anchors[(anchor.ordinal() + 1) % anchors.length]);
                rebuild = true;
            }).setTooltip(Tooltip.create(tr("anchor_hint", anchorLabel)));

            int fieldW = 34;
            int cursorX = x + anchorWidth + PAD;
            cursorX = offset(cursorX, y, fieldW, "x", min, () -> selected.layout().offsetX, selected::offsetX) + PAD;
            cursorX = offset(cursorX, y, fieldW, "y", min, () -> selected.layout().offsetY, selected::offsetY) + PAD;

            int scaleFieldW = 32;
            int scaleLabelW = font.width(tr("scale")) + 3;
            label(tr("scale"), cursorX, y, scaleLabelW, true);
            int sliderX = cursorX + scaleLabelW;
            int scaleFieldX = rightEdge - scaleFieldW;
            int sliderW = scaleFieldX - PAD - sliderX;
            if (sliderW >= 24) add(new ScaleSlider(sliderX, y, sliderW));
            field(scaleFieldX, y, scaleFieldW, tr("scale"), 50, 300, this::percent, this::scale, true);
        } else {
            int row1 = toolbar.inspectorRow(baseStart);
            int row1Right = x + w;
            if (tracker) {
                var caption = tr("style", styleOpen ? "▴" : "▾");
                int styleWidth = Math.min(w / 4, font.width(caption) + 10);
                button(row1Right - styleWidth, row1, styleWidth, caption, () -> {
                    styleOpen = !styleOpen;
                    stylePage = 0;
                    rebuild = true;
                });
                row1Right -= styleWidth + PAD;
            }
            int anchorWidth = Math.min(w / 3, font.width(anchorLabel) + 10);
            button(x, row1, anchorWidth, anchorLabel, () -> {
                var anchors = ClientConfig.CookingHud.Anchor.values();
                selected.anchor(anchors[(anchor.ordinal() + 1) % anchors.length]);
                rebuild = true;
            }).setTooltip(Tooltip.create(tr("anchor_hint", anchorLabel)));
            int fieldW = Math.max(26, Math.min(40, (row1Right - (x + anchorWidth + PAD) - 24) / 2));
            int cursorX = x + anchorWidth + PAD;
            cursorX = offset(cursorX, row1, fieldW, "x", min, () -> selected.layout().offsetX, selected::offsetX) + PAD;
            offset(cursorX, row1, fieldW, "y", min, () -> selected.layout().offsetY, selected::offsetY);

            int row2 = toolbar.inspectorRow(baseStart + 1);
            int rightEdge = x + w;
            add(new ToolButton(rightEdge - doneWidth, row2, doneWidth, Component.translatable("gui.done"),
                    JournalTheme.Button.PRIMARY, this::onClose));
            rightEdge -= doneWidth + PAD;
            button(rightEdge - resetWidth, row2, resetWidth, tr("reset"), () -> { selected.resetLayout(); rebuild = true; })
                    .setTooltip(Tooltip.create(tr("reset_hint")));
            rightEdge -= resetWidth + PAD;
            int scaleFieldW = 32;
            int scaleLabelW = font.width(tr("scale")) + 3;
            label(tr("scale"), x, row2, scaleLabelW, true);
            int sliderX = x + scaleLabelW;
            int scaleFieldX = rightEdge - scaleFieldW;
            int sliderW = scaleFieldX - PAD - sliderX;
            if (sliderW >= 20) add(new ScaleSlider(sliderX, row2, sliderW));
            field(scaleFieldX, row2, scaleFieldW, tr("scale"), 50, 300, this::percent, this::scale, true);
        }

        if (toolbar.styleRows() > 0) style(x, w);
        if (selected == HudLayoutTarget.SIDE_PANEL) prepareContainer();
    }

    private void style(int x, int w) {
        var c = ConfigManager.client().recipeHud;
        boolean paged = toolbar.styleRows() == 1;
        if (paged) {
            int y = toolbar.inspectorRow(0);
            button(x, y, 16, Component.literal("‹"), () -> { stylePage--; rebuild = true; }).active = stylePage > 0;
            button(x + w - 16, y, 16, Component.literal("›"), () -> { stylePage++; rebuild = true; }).active = stylePage < 2;
            x += 16 + PAD;
            w -= 2 * (16 + PAD);
        }
        int half = (w - PAD) / 2, right = x + half + PAD, other = w - half - PAD;
        for (int row = 0; row < toolbar.styleRows(); row++) {
            int y = toolbar.inspectorRow(row);
            switch (paged ? stylePage : row) {
                case 0 -> {
                    toggle(x, y, half, "dish", () -> c.showDishIcons, () -> c.showDishIcons = !c.showDishIcons);
                    toggle(right, y, other, "tool", () -> c.showToolIcons, () -> c.showToolIcons = !c.showToolIcons);
                }
                case 1 -> {
                    toggle(x, y, half, "ingredient", () -> c.showIngredientIcons, () -> c.showIngredientIcons = !c.showIngredientIcons);
                    toggle(right, y, other, "level_sizes", () -> c.levelSizes, () -> c.levelSizes = !c.levelSizes);
                }
                case 2 -> {
                    textSize(x, y, half, "main_size", () -> c.mainTextSize, n -> c.mainTextSize = n, true);
                    textSize(right, y, other, "nested_size", () -> c.nestedTextSize, n -> c.nestedTextSize = n, c.levelSizes);
                }
            }
        }
    }

    private void toggle(int x, int y, int width, String key, BooleanSupplier value, Runnable change) {
        button(x, y, width, tr("toggle", tr(key), Component.translatable(value.getAsBoolean() ? "options.on" : "options.off")), () -> {
            change.run();
            rebuild = true;
        });
    }

    private void textSize(int x, int y, int width, String key, IntSupplier value, IntConsumer set, boolean enabled) {
        int right = x + width;
        label(tr(key), x, y, width - 74, enabled);
        button(right - 72, y, 17, Component.literal("−"), () -> set.accept(Math.max(50, value.getAsInt() - 5))).active = enabled;
        field(right - 53, y, 34, tr(key), 50, 150, value, set, enabled);
        button(right - 17, y, 17, Component.literal("+"), () -> set.accept(Math.min(150, value.getAsInt() + 5))).active = enabled;
    }

    private int offset(int x, int y, int boxWidth, String key, int min, IntSupplier get, IntConsumer set) {
        Component caption = tr(key);
        int lw = font.width(caption) + 3;
        label(caption, x, y, lw, true);
        field(x + lw, y, boxWidth, caption, min, 8192, get, set, true);
        return x + lw + boxWidth;
    }

    private void label(Component text, int x, int y, int width, boolean enabled) {
        labels.add(new Label(text, x, y, width, enabled));
    }

    private <T extends AbstractWidget> T add(T widget) {
        controls.add(widget);
        return addWidget(widget);
    }

    private ToolButton button(int x, int y, int w, Component label, Runnable action) {
        return add(new ToolButton(x, y, w, label, JournalTheme.Button.NORMAL, action));
    }

    private final class ToolButton extends Button {
        private final JournalTheme.Button kind;
        private boolean selectedTab;
        ToolButton(int x, int y, int w, Component text, JournalTheme.Button kind, Runnable action) {
            super(x, y, w, HEIGHT, text, b -> { commitNumbers(); action.run(); }, DEFAULT_NARRATION);
            this.kind = kind;
            if (font.width(text) > w - 4) setTooltip(Tooltip.create(text));
        }

        @Override public void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            boolean hover = isHoveredOrFocused();
            if (selectedTab) {
                JournalTheme.box(g, getX(), getY(), getWidth(), HEIGHT, JournalTheme.accent(0x2A), JournalTheme.TEXT_ACCENT);
            } else {
                JournalTheme.button(g, getX(), getY(), getWidth(), HEIGHT, kind, hover, false, active);
            }
            String text = font.plainSubstrByWidth(getMessage().getString(), Math.max(0, getWidth() - 4));
            g.drawString(font, text, getX() + (getWidth() - font.width(text)) / 2, getY() + 4,
                    selectedTab ? JournalTheme.TEXT_ACCENT : JournalTheme.buttonText(kind, hover, active), false);
        }
    }

    private void field(int x, int y, int width, Component caption, int min, int max, IntSupplier get, IntConsumer set, boolean enabled) {
        var input = add(new NumberField(x, y, width, caption, min, max, get, set));
        input.active = enabled;
        input.setEditable(enabled);
        numbers.add(input);
    }

    /** A valid edit updates the renderer immediately. Finish clamps a number or restores an incomplete draft. */
    private final class NumberField extends JournalInputBox {
        private final int min, max;
        private final IntSupplier get;
        private final IntConsumer set;
        private boolean edited, syncing;

        NumberField(int x, int y, int w, Component caption, int min, int max, IntSupplier get, IntConsumer set) {
            super(TrackingHudPositionScreen.this.font, x, y, w, HEIGHT, caption);
            this.min = min;
            this.max = max;
            this.get = get;
            this.set = set;
            setMaxLength(9);
            setFilter(s -> s.matches("-?[0-9]*"));
            setTooltip(Tooltip.create(tr("range", caption, min, max)));
            syncValue();
            setResponder(s -> {
                if (syncing) return;
                edited = true;
                Integer n = number(s);
                boolean valid = n != null && n >= min && n <= max;
                setTextColor(valid ? JournalTheme.TEXT : JournalTheme.DANGER);
                if (valid) set.accept(n);
            });
        }

        private Integer number(String s) {
            return s.isEmpty() || s.equals("-") ? null : Integer.valueOf(s);
        }

        void finish() {
            if (!edited) return;
            Integer n = number(getValue());
            if (n != null) set.accept(Math.max(min, Math.min(max, n)));
            syncValue();
        }

        private void syncValue() {
            syncing = true;
            String actual = Integer.toString(get.getAsInt());
            if (!actual.equals(getValue())) setValue(actual);
            setTextColor(JournalTheme.TEXT);
            setTextColorUneditable(JournalTheme.TEXT_DISABLED);
            edited = syncing = false;
        }

        @Override public void setFocused(boolean focused) {
            if (!focused && isFocused()) finish();
            super.setFocused(focused);
        }
    }

    private void commitNumbers() {
        numbers.forEach(NumberField::finish);
    }

    private int percent() { return Math.round(selected.layout().scale * 100); }
    private void scale(int percent) { selected.scale(percent / 100F); }

    private final class ScaleSlider extends AbstractSliderButton {
        ScaleSlider(int x, int y, int w) {
            super(x, y, w, HEIGHT, tr("scale"), (percent() - 50) / 250.0);
            updateMessage();
        }
        @Override protected void updateMessage() { setMessage(tr("scale_value", percent())); }
        @Override protected void applyValue() {
            scale(50 + (int) Math.round(value * 250));
            updateMessage();
        }
        @Override public void renderWidget(GuiGraphics g, int mx, int my, float delta) {
            double actual = (percent() - 50) / 250.0;
            if (value != actual) {
                value = actual;
                updateMessage();
            }
            int x = getX(), y = getY(), w = getWidth();
            JournalTheme.rounded(g, x + 3, y + 6, w - 6, 4, JournalTheme.BAR_TRACK);
            int thumb = x + 4 + (int) Math.round(value * (w - 8));
            JournalTheme.rounded(g, x + 3, y + 6, thumb - x - 3, 4, JournalTheme.TEXT_ACCENT);
            JournalTheme.box(g, thumb - 3, y + 2, 6, HEIGHT - 4, JournalTheme.TEXT_ACCENT, JournalTheme.LINE_STRONG);
        }
    }

    private void choose(HudLayoutTarget target) {
        commitNumbers();
        selected = target;
        stylePage = 0;
        rebuild = true;
    }

    private void prepareContainer() {
        if (minecraft.player == null) {
            chest = null;
            container = new SidePanelLayout.Box((width - 176) / 2, (height - 166) / 2, 176, 166);
            return;
        }
        if (chest == null || chest.width != width || chest.height != height) {
            chest = new ReferenceChest(minecraft.player.getInventory());
            chest.init(minecraft, width, height);
        }
        container = new SidePanelLayout.Box(chest.getGuiLeft(), chest.getGuiTop(), chest.getXSize(), chest.getYSize());
    }

    /** Draw only the chest and its slots. The reference menu never becomes the player's active menu. */
    private static final class ReferenceChest extends ContainerScreen {
        ReferenceChest(Inventory inventory) {
            super(ChestMenu.threeRows(0, inventory), inventory, Component.translatable("container.chest"));
        }

        void draw(GuiGraphics g, float delta) {
            renderBg(g, delta, -1, -1);
            g.pose().pushPose();
            g.pose().translate(getGuiLeft(), getGuiTop(), 0);
            renderLabels(g, -1, -1);
            for (var slot : getMenu().slots) {
                var stack = slot.getItem();
                if (stack.isEmpty() || !slot.isActive()) continue;
                g.renderItem(stack, slot.x, slot.y);
                g.renderItemDecorations(font, stack, slot.x, slot.y);
            }
            g.pose().popPose();
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        if (rebuild) rebuildWidgets();
        JournalTheme.sync();
        g.fill(0, 0, width, height, 0x30000000);
        if (selected == HudLayoutTarget.SIDE_PANEL) {
            if (chest != null) chest.draw(g, delta);
            else JournalTheme.panel(g, container.left(), container.top(), container.width(), container.height());
            side = StatsSidePanel.renderPreview(g, container, width, height);
            outline(g, side, true);
        } else if (selected == HudLayoutTarget.LEVEL) {
            level = CookingExperienceHud.renderLevelPreview(g);
            tracking = CookingExperienceHud.renderTrackingPreview(g, level);
            outline(g, tracking, false);
            outline(g, level, true);
        } else {
            level = CookingExperienceHud.renderLevelPreview(g);
            outline(g, level, false);
            tracking = CookingExperienceHud.renderTrackingPreview(g, level);
            outline(g, tracking, true);
        }
        if (grabbed != null) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        var topBar = toolbar.targetBar();
        var botBar = toolbar.inspectorBar();
        JournalTheme.panel(g, topBar.left(), topBar.top(), topBar.width(), topBar.height());
        JournalTheme.panel(g, botBar.left(), botBar.top(), botBar.width(), botBar.height());
        if (toolbar.styleRows() > 0) {
            JournalTheme.divider(g, botBar.left() + PAD, toolbar.inspectorRow(toolbar.styleRows()) - 2, botBar.width() - 2 * PAD);
        }
        for (var label : labels) {
            g.drawString(font, font.plainSubstrByWidth(label.text().getString(), label.width()),
                    label.x(), label.y() + 4, label.enabled() ? JournalTheme.TEXT : JournalTheme.TEXT_DISABLED, false);
        }
        for (var input : numbers) if (!input.isFocused()) input.syncValue();
        for (var widget : controls) widget.render(g, mx, my, delta);
        g.pose().popPose();
    }

    private void outline(GuiGraphics g, CookingExperienceHud.Preview box, boolean active) {
        if (box == null) return;
        var p = box.position();
        float s = box.scale();
        JournalTheme.ring(g, Math.round((p.x() - 3) * s), Math.round((p.y() - 3) * s),
                Math.round((p.width() + 6) * s), Math.round((p.height() + 6) * s),
                active ? JournalTheme.TEXT_ACCENT : JournalTheme.ADJUSTED);
    }

    private CookingExperienceHud.Preview preview(HudLayoutTarget target) {
        return switch (target) {
            case LEVEL -> level;
            case TRACKING -> tracking;
            case SIDE_PANEL -> side;
        };
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        if (rebuild) rebuildWidgets();
        if (getFocused() instanceof NumberField input && !input.isMouseOver(x, y)) {
            input.finish();
            setFocused(null);
        }
        if (toolbar.contains(x, y)) {
            super.mouseClicked(x, y, button);
            return true;
        }

        var box = preview(selected);
        if (box == null || !box.contains(x, y)) {
            if (selected == HudLayoutTarget.SIDE_PANEL) return false;
            var other = selected == HudLayoutTarget.LEVEL ? HudLayoutTarget.TRACKING : HudLayoutTarget.LEVEL;
            box = preview(other);
            if (box == null || !box.contains(x, y)) return false;
            choose(other);
            rebuildWidgets();
        }
        setFocused(null);
        grabbed = box;
        grabX = x - box.position().x() * box.scale();
        grabY = y - box.position().y() * box.scale();
        return true;
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button != 0 || grabbed == null) return super.mouseDragged(x, y, button, dx, dy);
        float s = grabbed.scale();
        int sw = (int) (width / s), sh = (int) (height / s);
        var p = grabbed.position();
        int px = Math.max(3, Math.min(sw - p.width() - 3, (int) Math.round((x - grabX) / s)));
        int py = Math.max(3, Math.min(sh - p.height() - 3, (int) Math.round((y - grabY) / s)));
        if (selected == HudLayoutTarget.SIDE_PANEL) {
            SidePanelLayout.move(ConfigManager.client().sidePanelHud, container, new SidePanelLayout.Placement(p, s), px, py);
        } else {
            selected.move(sw, sh, p, px, py);
        }
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0 && grabbed != null) {
            grabbed = null;
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double amount) {
        if (grabbed != null || amount == 0 || toolbar.contains(x, y)) return false;
        commitNumbers();
        setFocused(null);
        scale(Math.max(50, Math.min(300, percent() + (amount > 0 ? 10 : -10))));
        return true;
    }

    @Override public boolean keyPressed(int key, int code, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (getFocused() instanceof NumberField input && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            input.finish();
            setFocused(null);
            return true;
        }
        return super.keyPressed(key, code, mods);
    }

    @Override public void removed() {
        commitNumbers();
        grabbed = null;
        ConfigManager.saveClient(ConfigManager.client());
        super.removed();
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
