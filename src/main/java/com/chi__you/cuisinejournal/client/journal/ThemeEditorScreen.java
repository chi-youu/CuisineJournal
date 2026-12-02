package com.chi__you.cuisinejournal.client.journal;

import com.chi__you.cuisinejournal.client.compat.CuisineUiSoundCompat;
import com.chi__you.cuisinejournal.config.ClientConfig;
import com.chi__you.cuisinejournal.config.ConfigManager;
import net.minecraft.client.gui.components.EditBox;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The custom preset's colours. The eight slots are listed on the left; the chosen one is edited on the
 * right with a saturation/brightness square, a hue strip and a hex field, above a sample that puts
 * every colour role to work. A row of chips copies a built-in preset as a starting point. Each change
 * is applied to the whole interface at once and saved shortly after.
 */
public final class ThemeEditorScreen extends Screen {
    private static final int PAD = 10, HUE_W = 10, FIELD_W = 62;
    private static final float SMALL = 0.75F;
    private static final String[] SLOT_KEYS = {"accent", "secondary", "background", "text", "good", "danger", "adjusted", "perfect"};

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final Screen parent;
    private final List<Hit> hits = new ArrayList<>();
    /** The colours when the editor opened, which 撤销更改 restores. */
    private final int[] original = new int[ClientConfig.CustomTheme.SLOTS];
    private int frameX, frameY, frameWidth, frameHeight, listX, listW, rowH, pickerX, pickerW, contentY, startY, savedY, chipX;
    /** While a saved set is being named, and the first saved set shown when they do not all fit. */
    private boolean naming, wrapPresets;
    private int savedOffset;
    private EditBox name;
    private int svX, svY, svW, svH, hueX;
    /** The chosen slot and the colour the picker currently shows for it. */
    private int slot, shown;
    /** HSB of the chosen colour, kept between edits so the hue survives greys and black. */
    private float hue, saturation, brightness;
    /** 0 none, 1 the square, 2 the hue strip. */
    private int dragging;
    /** Set while the hex field is filled from the picker, so its responder ignores the echo. */
    private boolean updating;
    private EditBox hex;
    private long saveAfter;

    public ThemeEditorScreen(Screen parent) {
        super(Component.translatable("cuisinejournal.theme_editor.title"));
        this.parent = parent;
        for (int i = 0; i < original.length; i++) original[i] = colours().get(i);
        select(0);
    }

    private static ClientConfig.CustomTheme colours() { return ConfigManager.client().appearance.custom; }

    private static Component tr(String key, Object... args) {
        return Component.translatable("cuisinejournal.theme_editor." + key, args);
    }

    @Override
    protected void init() {
        frameWidth = JournalLayout.extent(width, 400);
        frameHeight = JournalLayout.extent(height, 270);
        frameX = (width - frameWidth) / 2;
        frameY = (height - frameHeight) / 2;
        contentY = frameY + 27;
        startY = frameY + frameHeight - 38;
        listX = frameX + PAD;
        listW = Math.min(150, (frameWidth - PAD * 2) * 2 / 5);
        chipX = listX + (int) Math.ceil(Math.max(font.width(tr("start")), font.width(tr("saved"))) * SMALL) + 6;
        int remaining = frameX + frameWidth - PAD - chipX;
        int total = -4;
        for (JournalTheme.Palette preset : JournalTheme.PRESETS) {
            total += presetWidth(preset) + 4;
        }
        wrapPresets = total > remaining;
        if (wrapPresets) startY -= 14;
        savedY = startY - 16;
        // Room under the list for two lines of contrast warnings.
        rowH = Math.max(12, Math.min(18, (savedY - 20 - contentY) / ClientConfig.CustomTheme.SLOTS));
        pickerX = listX + listW + 12;
        pickerW = frameX + frameWidth - PAD - pickerX;
        svX = pickerX;
        svY = contentY;
        svW = Math.max(20, pickerW - HUE_W - 6);
        svH = Math.max(36, Math.min(72, (frameHeight - 85) / 3));
        hueX = svX + svW + 6;
        hex = addWidget(new EditBox(font, pickerX + 4, svY + svH + 9, FIELD_W - 8, 8, tr("hex")) {
            @Override public void insertText(String text) { if (text.matches("[#0-9a-fA-F]*")) super.insertText(text); }
        });
        hex.setBordered(false);
        hex.setMaxLength(7);
        hex.setResponder(this::typed);
        refreshHex();
        String draft = naming && name != null ? name.getValue() : "";
        name = addWidget(new EditBox(font, chipX + 4, savedY + 2, nameWidth() - 8, 8, tr("name")));
        name.setBordered(false);
        name.setMaxLength(ClientConfig.SavedTheme.NAME_LENGTH);
        name.visible = naming;
        name.setValue(draft);
        if (naming) setFocused(name);
    }

    /** The name field fills the saved row up to its 保存 and 取消 buttons. */
    private int nameWidth() {
        return frameX + frameWidth - PAD - chipX - buttonWidth(tr("save_confirm")) - buttonWidth(tr("cancel")) - 8;
    }

    private int buttonWidth(Component text) {
        return (int) Math.ceil(font.width(text) * SMALL) + 12;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        hits.clear();
        // A colour changed elsewhere (a reloaded config file) moves the picker along.
        if (dragging == 0 && !hex.isFocused() && colours().get(slot) != shown) select(slot);
        renderBackground(g, mx, my, delta);
        JournalTheme.panel(g, frameX, frameY, frameWidth, frameHeight);
        JournalTheme.rounded(g, frameX + PAD, frameY + 6, 3, 12, JournalTheme.TEXT_ACCENT);
        g.drawString(font, title.copy().withStyle(style -> style.withBold(true)), frameX + PAD + 7, frameY + 8, JournalTheme.TEXT, false);
        g.fill(frameX + 1, frameY + 21, frameX + frameWidth - 1, frameY + 22, JournalTheme.LINE);
        slots(g, mx, my);
        picker(g, mx, my);
        saved(g, mx, my);
        presets(g, mx, my);
        footer(g, mx, my);
        // The theme may have just changed under the fields.
        hex.setTextColor(JournalTheme.TEXT);
        name.setTextColor(JournalTheme.TEXT);
        hex.render(g, mx, my, delta);
        if (naming) name.render(g, mx, my, delta);
    }

    // ------------------------------------------------------------------ the eight colours

    /** Each colour as a swatch, its name and value; then warnings when text or accent would be hard to read. */
    private void slots(GuiGraphics g, int mx, int my) {
        var colours = colours();
        for (int i = 0; i < ClientConfig.CustomTheme.SLOTS; i++) {
            int y = contentY + i * rowH, h = rowH - 1;
            boolean on = i == slot, hover = !on && inside(mx, my, listX, y, listW, h);
            if (on) JournalTheme.selectedRow(g, listX, y, listW, h);
            else if (hover) JournalTheme.hoverRow(g, listX, y, listW, h);
            int sy = y + (h - 10) / 2;
            JournalTheme.box(g, listX + 6, sy, 10, 10, 0xFF000000 | colours.get(i), JournalTheme.LINE_STRONG);
            g.drawString(font, tr("slot." + SLOT_KEYS[i]), listX + 21, y + (h - 8) / 2, on ? JournalTheme.TEXT_ACCENT : JournalTheme.TEXT, false);
            String value = ClientConfig.formatColour(colours.get(i));
            small(g, Component.literal(value), listX + listW - 4 - (int) Math.ceil(font.width(value) * SMALL), y + (h - 6) / 2,
                    JournalTheme.TEXT_FAINT);
            int index = i;
            hits.add(new Hit(listX, y, listW, h, () -> select(index)));
        }
        int y = contentY + ClientConfig.CustomTheme.SLOTS * rowH + 3;
        int background = colours.get(ClientConfig.CustomTheme.BACKGROUND);
        double text = JournalTheme.contrast(colours.get(ClientConfig.CustomTheme.TEXT), background);
        double accent = JournalTheme.contrast(colours.get(ClientConfig.CustomTheme.ACCENT), background);
        if (text < 4.5) y = warning(g, tr("low_text", ratio(text)), y);
        if (accent < 3) warning(g, tr("low_accent", ratio(accent)), y);
    }

    private int warning(GuiGraphics g, Component text, int y) {
        g.drawString(font, "!", listX + 2, y, JournalTheme.DANGER, false);
        small(g, Component.literal(font.plainSubstrByWidth(text.getString(), (int) ((listW - 9) / SMALL))), listX + 9, y + 1, JournalTheme.DANGER);
        return y + 9;
    }

    private static String ratio(double value) {
        return String.format(java.util.Locale.ROOT, "%.1f:1", value);
    }

    // ------------------------------------------------------------------ picker

    /** Square (saturation across, brightness down), hue strip, hex field with old/new swatch, description and sample. */
    private void picker(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < svW; i++) {
            float s = svW == 1 ? 1F : i / (float) (svW - 1);
            g.fillGradient(svX + i, svY, svX + i + 1, svY + svH, Color.HSBtoRGB(hue, s, 1F), 0xFF000000);
        }
        JournalTheme.border(g, svX - 1, svY - 1, svW + 2, svH + 2, JournalTheme.LINE_STRONG);
        int px = svX + Math.round(saturation * (svW - 1)), py = svY + Math.round((1 - brightness) * (svH - 1));
        JournalTheme.border(g, px - 3, py - 3, 7, 7, 0xFF000000);
        JournalTheme.border(g, px - 2, py - 2, 5, 5, 0xFFFFFFFF);
        for (int k = 0; k < 6; k++) {
            int top = svY + k * svH / 6, bottom = svY + (k + 1) * svH / 6;
            g.fillGradient(hueX, top, hueX + HUE_W, bottom, Color.HSBtoRGB(k / 6F, 1F, 1F), Color.HSBtoRGB((k + 1) / 6F, 1F, 1F));
        }
        JournalTheme.border(g, hueX - 1, svY - 1, HUE_W + 2, svH + 2, JournalTheme.LINE_STRONG);
        int hy = svY + Math.round(hue * (svH - 1));
        g.fill(hueX - 2, hy - 1, hueX + HUE_W + 2, hy + 2, 0xFF000000);
        g.fill(hueX - 1, hy, hueX + HUE_W + 1, hy + 1, 0xFFFFFFFF);

        int fy = svY + svH + 6;
        JournalTheme.field(g, pickerX, fy, FIELD_W, 14, hex.isFocused(), inside(mx, my, pickerX, fy, FIELD_W, 14));
        // Old colour on the left (a click restores it), new on the right.
        int sx = pickerX + FIELD_W + 6, sw = 36;
        JournalTheme.rounded(g, sx, fy, sw / 2, 14, 0xFF000000 | original[slot]);
        JournalTheme.rounded(g, sx + sw / 2, fy, sw - sw / 2, 14, 0xFF000000 | colours().get(slot));
        JournalTheme.outline(g, sx, fy, sw, 14, JournalTheme.LINE_STRONG);
        hits.add(new Hit(sx, fy, sw / 2, 14, () -> { colours().set(slot, original[slot]); select(slot); save(); }));
        int nx = sx + sw + 8;
        g.drawString(font, font.plainSubstrByWidth(tr("slot." + SLOT_KEYS[slot]).getString(), Math.max(0, pickerX + pickerW - nx)), nx, fy + 3,
                JournalTheme.TEXT, false);
        int dy = fy + 18;
        small(g, Component.literal(font.plainSubstrByWidth(tr("slot." + SLOT_KEYS[slot] + ".desc").getString(), (int) (pickerW / SMALL))),
                pickerX, dy, JournalTheme.TEXT_DIM);
        sample(g, pickerX, dy + 11, pickerW, savedY - 6);
    }

    /** Every colour role at work, as far as the space allows: heading, item with count, state words, a bar and both buttons. */
    private void sample(GuiGraphics g, int x, int y, int w, int bottom) {
        bottom = Math.min(bottom, y + 80);
        if (bottom - y < 30) return;
        JournalTheme.well(g, x, y, w, bottom - y);
        int cx = x + 6, right = x + w - 6, cy = y + 5, limit = bottom - 4;
        JournalTheme.rounded(g, cx, cy, 2, 9, JournalTheme.TEXT_ACCENT);
        g.drawString(font, tr("sample.title"), cx + 6, cy + 1, JournalTheme.TEXT, false);
        small(g, tr("sample.body"), cx + 8 + font.width(tr("sample.title")), cy + 2, JournalTheme.TEXT_DIM);
        cy += 13;
        if (cy + 9 > limit) return;
        g.drawString(font, tr("sample.item"), cx, cy, JournalTheme.DISCOVERY, false);
        g.drawString(font, "1 / 3", right - font.width("1 / 3"), cy, JournalTheme.TEXT_ACCENT, false);
        cy += 11;
        if (cy + 9 > limit) return;
        g.drawString(font, tr("sample.done"), cx, cy, JournalTheme.TEXT_GOOD, false);
        g.drawString(font, "3 / 3", right - font.width("3 / 3"), cy, JournalTheme.TEXT_GOOD, false);
        cy += 11;
        if (cy + 9 > limit) return;
        int tx = cx;
        for (var role : List.of(new Object[]{"sample.danger", JournalTheme.DANGER}, new Object[]{"sample.adjusted", JournalTheme.ADJUSTED},
                new Object[]{"sample.perfect", JournalTheme.PERFECT})) {
            Component word = tr((String) role[0]);
            g.drawString(font, word, tx, cy, (int) role[1], false);
            tx += font.width(word) + 10;
        }
        cy += 12;
        if (cy + 4 > limit) return;
        JournalTheme.bar(g, cx, cy, right - cx, 4, 0.62F, false);
        cy += 9;
        if (cy + 14 > limit) return;
        Component ok = tr("sample.primary"), cancel = tr("sample.normal");
        int bw = font.width(ok) + 16, nw = font.width(cancel) + 16;
        JournalTheme.button(g, cx, cy, bw, 14, JournalTheme.Button.PRIMARY, false, false, true);
        g.drawString(font, ok, cx + 8, cy + 3, JournalTheme.buttonText(JournalTheme.Button.PRIMARY, false, true), false);
        JournalTheme.button(g, cx + bw + 6, cy, nw, 14, JournalTheme.Button.NORMAL, false, false, true);
        g.drawString(font, cancel, cx + bw + 14, cy + 3, JournalTheme.buttonText(JournalTheme.Button.NORMAL, false, true), false);
    }

    // ------------------------------------------------------------------ presets and footer

    /**
     * The player's saved sets, each marked with its accent: a click applies one, the × shown on hover
     * removes it. The last chip saves the current colours under a name typed in place of the row.
     */
    private void saved(GuiGraphics g, int mx, int my) {
        var saved = ConfigManager.client().appearance.saved;
        small(g, tr("saved"), listX, savedY + 3, JournalTheme.TEXT_FAINT);
        int end = frameX + frameWidth - PAD;
        if (naming) {
            int fieldW = nameWidth();
            JournalTheme.field(g, chipX, savedY - 1, fieldW, 13, name.isFocused(), inside(mx, my, chipX, savedY - 1, fieldW, 13));
            int bx = chipX + fieldW + 4;
            boolean canSave = saved.size() < ClientConfig.SavedTheme.LIMIT
                    || saved.stream().anyMatch(entry -> entry.name.equals(name.getValue().strip()));
            smallButton(g, tr("save_confirm"), bx, JournalTheme.Button.PRIMARY, canSave, mx, my, this::saveAs);
            smallButton(g, tr("cancel"), bx + buttonWidth(tr("save_confirm")) + 4, JournalTheme.Button.NORMAL, true, mx, my, this::stopNaming);
            return;
        }
        Component add = tr("save");
        int addW = buttonWidth(add), addX = end - addW, x = chipX, shownCount = 0;
        if (savedOffset >= saved.size()) savedOffset = 0;
        boolean more = false;
        for (int i = savedOffset; i < saved.size(); i++) {
            var entry = saved.get(i);
            // Reserve the page arrow on later pages too. A long name still gets a clickable first chip.
            int right = addX - 4 - (i < saved.size() - 1 || savedOffset > 0 ? 16 : 0);
            int w = Math.min((int) Math.ceil(font.width(entry.name) * SMALL) + 25, right - chipX);
            if (x + w > right) { more = true; break; }
            boolean hover = inside(mx, my, x, savedY, w, 12), overDelete = hover && inside(mx, my, x + w - 10, savedY, 10, 12);
            JournalTheme.chip(g, x, savedY, w, 12, false, hover && !overDelete, JournalTheme.TEXT_ACCENT);
            int[] rgb = entry.rgb();
            JournalTheme.rounded(g, x + 4, savedY + 3, 6, 6, 0xFF000000 | rgb[ClientConfig.CustomTheme.ACCENT]);
            small(g, Component.literal(font.plainSubstrByWidth(entry.name, (int) ((w - 25) / SMALL))), x + 13, savedY + 3, hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM);
            if (hover) small(g, Component.literal("×"), x + w - 8, savedY + 3, overDelete ? JournalTheme.DANGER : JournalTheme.TEXT_FAINT);
            int index = i;
            hits.add(new Hit(x + w - 10, savedY, 10, 12, () -> delete(index)));
            hits.add(new Hit(x, savedY, w, 12, () -> copy(rgb)));
            x += w + 4;
            shownCount++;
        }
        if (more || savedOffset > 0) {
            boolean hover = inside(mx, my, x, savedY, 12, 12);
            JournalTheme.chip(g, x, savedY, 12, 12, false, hover, JournalTheme.TEXT_ACCENT);
            small(g, Component.literal(more ? "›" : "‹"), x + 4, savedY + 3, hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM);
            int next = more ? savedOffset + shownCount : 0;
            hits.add(new Hit(x, savedY, 12, 12, () -> savedOffset = next));
        } else if (saved.isEmpty()) {
            small(g, tr("saved.empty"), x, savedY + 3, JournalTheme.TEXT_FAINT);
        }
        boolean hover = inside(mx, my, addX, savedY, addW, 12);
        JournalTheme.chip(g, addX, savedY, addW, 12, false, hover, JournalTheme.TEXT_ACCENT);
        small(g, add, addX + 6, savedY + 3, hover ? JournalTheme.TEXT : JournalTheme.TEXT_ACCENT);
        hits.add(new Hit(addX, savedY, addW, 12, this::startNaming));
    }

    private void smallButton(GuiGraphics g, Component text, int x, JournalTheme.Button kind, boolean enabled, int mx, int my, Runnable action) {
        int w = buttonWidth(text);
        boolean hover = inside(mx, my, x, savedY - 1, w, 13);
        JournalTheme.button(g, x, savedY - 1, w, 13, kind, hover, false, enabled);
        small(g, text, x + 6, savedY + 3, JournalTheme.buttonText(kind, hover, enabled));
        if (enabled) hits.add(new Hit(x, savedY - 1, w, 13, action));
    }

    private void startNaming() {
        naming = true;
        name.visible = true;
        var saved = ConfigManager.client().appearance.saved;
        name.setValue(saved.size() >= ClientConfig.SavedTheme.LIMIT ? saved.get(savedOffset).name : defaultName());
        name.moveCursorToEnd(false);
        name.setHighlightPos(0);
        setFocused(name);
    }

    private void stopNaming() {
        naming = false;
        name.visible = false;
        setFocused(null);
    }

    /** Saves the current colours; a name already in the list is updated rather than added twice. */
    private void saveAs() {
        var saved = ConfigManager.client().appearance.saved;
        String text = ClientConfig.shorten(name.getValue().strip(), ClientConfig.SavedTheme.NAME_LENGTH);
        String key = text.isEmpty() ? defaultName() : text;
        int[] rgb = colours().rgb();
        var same = saved.stream().filter(entry -> entry.name.equals(key)).findFirst();
        if (same.isPresent()) same.get().colours(rgb);
        else if (saved.size() < ClientConfig.SavedTheme.LIMIT) saved.add(new ClientConfig.SavedTheme(key, rgb));
        else return;
        stopNaming();
        save();
    }

    private void delete(int index) {
        var saved = ConfigManager.client().appearance.saved;
        if (index < 0 || index >= saved.size()) return;
        saved.remove(index);
        if (savedOffset >= saved.size()) savedOffset = 0;
        save();
    }

    /** "我的配色 N" with the first N not already taken. */
    private static String defaultName() {
        var saved = ConfigManager.client().appearance.saved;
        for (int n = saved.size() + 1; ; n++) {
            String candidate = tr("saved.default", n).getString();
            if (saved.stream().noneMatch(entry -> entry.name.equals(candidate))) return candidate;
        }
    }

    private Component presetName(JournalTheme.Palette preset) {
        return Component.translatable("cuisinejournal.settings.theme." + preset.id);
    }

    private int presetWidth(JournalTheme.Palette preset) {
        return (int) Math.ceil(font.width(presetName(preset)) * SMALL) + 16;
    }

    /** One chip per built-in preset, marked with its accent; a click copies all eight colours from it. */
    private void presets(GuiGraphics g, int mx, int my) {
        small(g, tr("start"), listX, startY + 3, JournalTheme.TEXT_FAINT);
        int x = chipX, y = startY;
        int end = frameX + frameWidth - PAD;
        for (int i = 0; i < JournalTheme.PRESETS.size(); i++) {
            if (wrapPresets && i == 3) {
                x = chipX;
                y += 14;
            }
            JournalTheme.Palette preset = JournalTheme.PRESETS.get(i);
            int w = wrapPresets ? Math.min(presetWidth(preset), (end - chipX - 8) / 3) : presetWidth(preset);
            boolean hover = inside(mx, my, x, y, w, 12);
            JournalTheme.chip(g, x, y, w, 12, false, hover, JournalTheme.TEXT_ACCENT);
            JournalTheme.rounded(g, x + 4, y + 3, 6, 6, preset.accent);
            String label = font.plainSubstrByWidth(presetName(preset).getString(), (int) ((w - 16) / SMALL));
            small(g, Component.literal(label), x + 13, y + 3, hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM);
            hits.add(new Hit(x, y, w, 12, () -> copy(JournalTheme.colours(preset))));
            x += w + 4;
        }
    }

    private void footer(GuiGraphics g, int mx, int my) {
        int by = frameY + frameHeight - 20;
        int[] now = new int[ClientConfig.CustomTheme.SLOTS];
        for (int i = 0; i < now.length; i++) now[i] = colours().get(i);
        boolean changed = !Arrays.equals(now, original);
        Component revert = tr("revert");
        int rw = font.width(revert) + 16;
        boolean revertHover = changed && inside(mx, my, listX, by, rw, 14);
        JournalTheme.button(g, listX, by, rw, 14, JournalTheme.Button.NORMAL, revertHover, false, changed);
        g.drawString(font, revert, listX + 8, by + 3, JournalTheme.buttonText(JournalTheme.Button.NORMAL, revertHover, changed), false);
        if (changed) hits.add(new Hit(listX, by, rw, 14, () -> copy(original)));
        Component done = Component.translatable("gui.done");
        int bw = font.width(done) + 20, bx = frameX + frameWidth - PAD - bw;
        boolean hover = inside(mx, my, bx, by, bw, 14);
        JournalTheme.button(g, bx, by, bw, 14, JournalTheme.Button.PRIMARY, hover, false, true);
        g.drawString(font, done, bx + 10, by + 3, JournalTheme.buttonText(JournalTheme.Button.PRIMARY, hover, true), false);
        hits.add(new Hit(bx, by, bw, 14, this::onClose));
    }

    // ------------------------------------------------------------------ editing

    private void select(int index) {
        slot = index;
        shown = colours().get(index);
        float[] hsb = hsb(shown);
        // Greys and black carry no hue (black no saturation either); the markers stay where they were.
        if (hsb[1] > 0 && hsb[2] > 0) hue = hsb[0];
        if (hsb[2] > 0) saturation = hsb[1];
        brightness = hsb[2];
        refreshHex();
    }

    private void copy(int[] rgb) {
        for (int i = 0; i < rgb.length; i++) colours().set(i, rgb[i]);
        select(slot);
        save();
    }

    private void pick() {
        int rgb = Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
        shown = rgb;
        if (rgb != colours().get(slot)) {
            colours().set(slot, rgb);
            save();
        }
        refreshHex();
    }

    private void typed(String value) {
        if (updating || value.replace("#", "").length() != 6) return;
        int rgb = ClientConfig.parseColour(value, -1);
        if (rgb < 0 || rgb == colours().get(slot)) return;
        colours().set(slot, rgb);
        shown = rgb;
        float[] hsb = hsb(rgb);
        if (hsb[1] > 0 && hsb[2] > 0) hue = hsb[0];
        if (hsb[2] > 0) saturation = hsb[1];
        brightness = hsb[2];
        save();
    }

    private void refreshHex() {
        if (hex == null) return;
        updating = true;
        hex.setValue(ClientConfig.formatColour(colours().get(slot)));
        updating = false;
    }

    private static float[] hsb(int rgb) {
        return Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
    }

    private void drag(double mx, double my) {
        if (dragging == 1) {
            saturation = unit((mx - svX) / Math.max(1, svW - 1));
            brightness = 1F - unit((my - svY) / Math.max(1, svH - 1));
        } else {
            hue = unit((my - svY) / Math.max(1, svH - 1));
        }
        pick();
    }

    private static float unit(double value) {
        return (float) Math.max(0, Math.min(1, value));
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            int area = inside(mx, my, svX, svY, svW, svH) ? 1 : inside(mx, my, hueX - 2, svY, HUE_W + 4, svH) ? 2 : 0;
            if (area != 0) {
                setFocused(null);
                dragging = area;
                drag(mx, my);
                return true;
            }
            for (Hit hit : hits) {
                if (hit.contains(mx, my)) {
                    setFocused(null);
                    CuisineUiSoundCompat.click();
                    hit.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != 0) {
            drag(mx, my);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging != 0) {
            dragging = 0;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (naming && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            saveAs();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (naming) stopNaming();
            else onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void small(GuiGraphics g, Component text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(SMALL, SMALL, 1F);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void save() {
        saveAfter = System.nanoTime() + 250_000_000L;
    }

    @Override
    public void tick() {
        super.tick();
        if (saveAfter != 0 && System.nanoTime() >= saveAfter) flush();
    }

    private void flush() {
        if (saveAfter == 0) return;
        saveAfter = 0;
        ConfigManager.saveClient(ConfigManager.client());
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        flush();
        super.removed();
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }
}
