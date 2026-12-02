package com.chi__you.cuisinejournal.client.journal;

import com.chi__you.cuisinejournal.client.ClientJournalState;
import com.chi__you.cuisinejournal.client.compat.CuisineUiSoundCompat;
import com.chi__you.cuisinejournal.client.journal.edit.PixelIcons;
import com.chi__you.cuisinejournal.config.ClientConfig;
import com.chi__you.cuisinejournal.config.ConfigManager;
import com.chi__you.cuisinejournal.network.Network;
import com.chi__you.cuisinejournal.network.Packets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Settings (design: 百味纪设置页设计稿.html), three tabs:
 * <ul>
 *   <li>客户端 — this computer only: growth notifications as one row of chips, XP popups, sounds,
 *       the cooking-level HUD (off / on change / always), food icon size, the workstation side
 *       panel and the Shift fold for production details. Pinned recipes stay hidden until done.</li>
 *   <li>外观 — local journal presets and colour editor.</li>
 *   <li>服务器 — admins change the world's rules: food mode, its defaults and independent toggles
 *       (with "随模式" / "已手动修改 · 恢复"), stars (off / per subcategory / per dish) and
 *       discovery. Everyone else sees the same rows greyed out.</li>
 * </ul>
 * One row = label, faint hint, control on the right; the whole row is not a button, only the
 * control is.
 */
public final class ClientSettingsScreen extends Screen {
    private static final int PAD = 10;
    /** Row pitch, section-header height and gap before a section; widened when the frame has room. */
    private int row = 13, sectionHeight = 10, sectionGap = 3;
    /** Control sizing: text scale, box height, horizontal padding, switch size and label offset. */
    private boolean large;
    private float ctl = SMALL;
    private int ctlH = 10, ctlPad = 8, tw = 14, th = 7, labelOff = 2;
    private static final float SMALL = 0.75F;

    private record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final Screen parent;
    private final List<Hit> hits = new ArrayList<>();
    private boolean serverTab, appearanceTab;
    private int frameX, frameY, frameWidth, frameHeight;
    /** Dropdown being shown (0 none, 1 discovery mode, 2 sharing) and where. */
    private int openMenu, menuX, menuY, menuW;
    private int serverScroll, serverScrollMax;
    private long saveAfter;

    public ClientSettingsScreen(Screen parent) {
        super(Component.translatable("cuisinejournal.settings.title"));
        this.parent = parent;
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable("cuisinejournal.settings." + key, args);
    }

    @Override
    protected void init() {
        frameWidth = JournalLayout.extent(width, 400);
        frameHeight = JournalLayout.extent(height, 270);
        frameX = (width - frameWidth) / 2;
        frameY = (height - frameHeight) / 2;
        // Tallest tab: locked note + 3 sections + 2 gaps + 9 rows = 14r - 19.
        int room = frameHeight - 27 - 24;
        row = Math.max(13, Math.min(17, (room + 19) / 14));
        sectionHeight = row - 3;
        sectionGap = row - 10;
        // Once rows are loose enough, controls switch to full-size text and taller boxes.
        large = row >= 16 && frameWidth >= 360;
        ctl = large ? 1F : SMALL;
        ctlH = large ? 13 : 10;
        ctlPad = large ? 10 : 8;
        tw = large ? 18 : 14;
        th = large ? 9 : 7;
        labelOff = (row - 9) / 2;
    }

    /** Top of a control box centred in the row starting at {@code y}. */
    private int boxTop(int y) { return y + (row - ctlH) / 2; }

    /** Text baseline inside a control box whose top is {@code top}. */
    private int textIn(int top) { return top + (large ? 3 : 2); }

    private int ctlWidth(Component text) { return (int) Math.ceil(font.width(text) * ctl); }

    /** Control text: full size in the large layout, otherwise the small 0.75 scale. */
    private void ctlText(GuiGraphics g, Component text, int x, int y, int color) {
        if (large) g.drawString(font, text, x, y, color, false);
        else small(g, text, x, y, color);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        hits.clear();
        renderBackground(g, mx, my, partialTick);
        JournalTheme.panel(g, frameX, frameY, frameWidth, frameHeight);
        // Tabs on the right of the title bar.
        int tx = frameX + frameWidth - PAD;
        for (int i = 2; i >= 0; i--) {
            boolean on = i == (serverTab ? 2 : appearanceTab ? 1 : 0);
            Component label = tr(i == 2 ? "tab.server" : i == 1 ? "tab.appearance" : "tab.client");
            int w = font.width(label);
            tx -= w;
            boolean hover = inside(mx, my, tx - 2, frameY + 4, w + 4, 16);
            if (on) JournalTheme.rounded(g, tx - 4, frameY + 5, w + 8, 14, JournalTheme.accent(0x2A));
            else if (hover) JournalTheme.rounded(g, tx - 4, frameY + 5, w + 8, 14, JournalTheme.hover(0x14));
            g.drawString(font, label, tx, frameY + 8, on ? JournalTheme.TEXT_ACCENT : hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM, false);
            int tab = i;
            hits.add(new Hit(tx - 2, frameY + 4, w + 4, 16, () -> { serverTab = tab == 2; appearanceTab = tab == 1; openMenu = 0; }));
            tx -= 14;
        }
        int titleX = frameX + PAD + 7;
        JournalTheme.rounded(g, frameX + PAD, frameY + 6, 3, 12, JournalTheme.TEXT_ACCENT);
        g.drawString(font, Language.getInstance().getVisualOrder(font.substrByWidth(
                title.copy().withStyle(style -> style.withBold(true)), Math.max(0, tx - titleX))),
                titleX, frameY + 8, JournalTheme.TEXT, false);
        g.fill(frameX + 1, frameY + 21, frameX + frameWidth - 1, frameY + 22, JournalTheme.LINE);

        int x = frameX + PAD, w = frameWidth - PAD * 2, y = frameY + 27;
        if (serverTab) {
            int bottom = frameY + frameHeight - 24;
            int firstRowHit = hits.size();
            g.enableScissor(x, y, x + w, bottom);
            serverRows(g, x, y - serverScroll, w, mx, my);
            g.disableScissor();
            hits.subList(firstRowHit, hits.size()).removeIf(hit -> hit.y() < y || hit.y() + hit.h() > bottom);
            if (serverScrollMax > 0) {
                int viewport = bottom - y, thumb = Math.max(5, viewport * viewport / (viewport + serverScrollMax));
                JournalTheme.scrollbar(g, x + w + 3, y, 2, viewport, y + (viewport - thumb) * serverScroll / serverScrollMax, thumb, false);
            }
        }
        else if (appearanceTab) appearanceRows(g, x, y, w, mx, my);
        else clientRows(g, x, y, w, mx, my);

        Component done = tr("done");
        int bw = font.width(done) + 20, bx = frameX + frameWidth - PAD - bw, by = frameY + frameHeight - 20;
        boolean hover = inside(mx, my, bx, by, bw, 14);
        JournalTheme.button(g, bx, by, bw, 14, JournalTheme.Button.PRIMARY, hover, false, true);
        g.drawString(font, done, bx + 10, by + 3, JournalTheme.buttonText(JournalTheme.Button.PRIMARY, hover, true), false);
        hits.add(new Hit(bx, by, bw, 14, this::onClose));
        if (!serverTab && !appearanceTab) small(g, tr("client_hint"), frameX + PAD, by + 4, JournalTheme.TEXT_FAINT);

        if (openMenu != 0) renderMenu(g, mx, my);
    }

    // ------------------------------------------------------------------ client tab

    private void clientRows(GuiGraphics g, int x, int y, int w, int mx, int my) {
        ClientConfig config = ConfigManager.client();
        ClientConfig.Notifications n = config.notifications;
        y = section(g, tr("sec.notifications"), x, y, w);
        // Five growth notifications as chips on one row.
        label(g, tr("growth"), null, x, y);
        String[] keys = {"discover", "star", "level", "challenge", "milestone"};
        boolean[] values = {n.discoveries, n.masteryRanks, n.levelUps, n.challenges, n.milestones};
        int cx = x + w;
        for (int i = keys.length - 1; i >= 0; i--) {
            Component chip = tr("chip." + keys[i]);
            int cw = ctlWidth(chip) + ctlPad;
            cx -= cw;
            int index = i;
            chip(g, chip, cx, boxTop(y), cw, values[i], mx, my, () -> {
                switch (index) {
                    case 0 -> n.discoveries = !n.discoveries;
                    case 1 -> n.masteryRanks = !n.masteryRanks;
                    case 2 -> n.levelUps = !n.levelUps;
                    case 3 -> n.challenges = !n.challenges;
                    default -> n.milestones = !n.milestones;
                }
                save();
            });
            cx -= large ? 4 : 3;
        }
        y += row;
        y = toggleRow(g, tr("xp"), tr("xp.hint"), x, y, w, n.xpPopups, mx, my, () -> { n.xpPopups = !n.xpPopups; save(); });
        y = toggleRow(g, tr("sound"), tr("sound.hint"), x, y, w, n.playSounds, mx, my, () -> { n.playSounds = !n.playSounds; save(); });

        y = section(g, tr("sec.interface"), x, y + sectionGap, w);
        ClientConfig.CookingHud hud = config.cookingHud;
        int hudMode = !hud.enabled ? 0 : hud.onlyWhileActive ? 1 : 2;
        y = segmentRow(g, tr("hud"), null, x, y, w, new String[]{"off", "hud.change", "hud.always"}, hudMode, mx, my, i -> {
            hud.enabled = i != 0;
            if (i != 0) hud.onlyWhileActive = i == 1;
            save();
        });
        if (com.chi__you.cuisinejournal.food.CuisineFoodClientState.active()) {
            y = segmentRow(g, tr("icons"), null, x, y, w, new String[]{"icons.large", "icons.small"},
                    config.foodHud.useLargeFoodIcons ? 0 : 1, mx, my, i -> { config.foodHud.useLargeFoodIcons = i == 0; save(); });
            y = toggleRow(g, tr("regen"), null, x, y, w, config.foodHud.showRegenRate, mx, my,
                    () -> { config.foodHud.showRegenRate = !config.foodHud.showRegenRate; save(); });
        }
        y = segmentRow(g, tr("panel"), null, x, y, w, new String[]{"off", "on"},
                config.journal.sidePanel == ClientConfig.SidePanel.OFF ? 0 : 1, mx, my, true, choice -> {
                    config.journal.sidePanel = choice == 0 ? ClientConfig.SidePanel.OFF : ClientConfig.SidePanel.CULINARY;
                    save();
                });
        label(g, tr("hud_layout"), null, x, y);
        int top = boxTop(y);
        Component layoutOpen = tr("hud_layout.open");
        int bw = Math.max(36, ctlWidth(layoutOpen) + ctlPad + 4);
        int bx = x + w - bw;
        boolean hover = inside(mx, my, bx, top, bw, ctlH);
        JournalTheme.button(g, bx, top, bw, ctlH, JournalTheme.Button.NORMAL, hover, false, true);
        ctlText(g, layoutOpen, bx + (bw - ctlWidth(layoutOpen)) / 2, textIn(top),
                JournalTheme.buttonText(JournalTheme.Button.NORMAL, hover, true));
        hits.add(new Hit(bx, top, bw, ctlH, () -> minecraft.setScreen(new TrackingHudPositionScreen(this))));
        y += row;
        int shiftY = y;
        toggleRow(g, tr("shift"), null, x, y, w, config.tooltips.requireModifier, mx, my,
                () -> { config.tooltips.requireModifier = !config.tooltips.requireModifier; save(); });
        small(g, tr("shift.hint"), x, shiftY + labelOff + 10, JournalTheme.TEXT_FAINT);
    }

    // ------------------------------------------------------------------ appearance tab

    /** Preset cards, four to a row, sized to whatever the frame leaves above the footer; the custom card takes two cells. */
    private void appearanceRows(GuiGraphics g, int x, int y, int w, int mx, int my) {
        y = section(g, tr("sec.theme"), x, y, w);
        List<JournalTheme.Palette> presets = JournalTheme.PRESETS;
        int columns = 4, gap = large ? 8 : 6;
        int rows = (presets.size() + 2 + columns - 1) / columns;
        int cardW = (w - gap * (columns - 1)) / columns;
        int room = frameY + frameHeight - 26 - y - 11;
        int cardH = Math.max(40, Math.min(large ? 90 : 76, (room - gap * (rows - 1)) / rows));
        String current = ConfigManager.client().appearance.theme;
        for (int i = 0; i < presets.size(); i++) {
            int cx = x + (i % columns) * (cardW + gap), cy = y + (i / columns) * (cardH + gap);
            presetCard(g, presets.get(i), cx, cy, cardW, cardH, presets.get(i).id.equals(current), mx, my);
        }
        int last = presets.size();
        customCard(g, x + (last % columns) * (cardW + gap), y + (last / columns) * (cardH + gap), cardW * 2 + gap, cardH,
                ClientConfig.THEME_CUSTOM.equals(current), mx, my);
        int hintY = y + rows * (cardH + gap) - gap + 3;
        small(g, Component.literal(font.plainSubstrByWidth(tr("theme.hint").getString(), (int) (w / SMALL))),
                x, hintY, JournalTheme.TEXT_FAINT);
    }

    /** One preset: a miniature journal in its colours, then its name and a one-line description. */
    private void presetCard(GuiGraphics g, JournalTheme.Palette preset, int cx, int cy, int cw, int ch,
                            boolean on, int mx, int my) {
        boolean hover = !on && inside(mx, my, cx, cy, cw, ch);
        JournalTheme.box(g, cx, cy, cw, ch, on ? JournalTheme.accent(0x1E) : hover ? JournalTheme.hover(0x12) : JournalTheme.CARD,
                on ? JournalTheme.TEXT_ACCENT : hover ? JournalTheme.LINE_HOVER : JournalTheme.LINE);
        int pad = 4, textBlock = 21;
        int previewH = Math.max(12, ch - pad * 2 - textBlock);
        JournalTheme.preview(g, preset, cx + pad, cy + pad, cw - pad * 2, previewH);
        int ty = cy + pad + previewH + 4;
        int nameRoom = cw - pad * 2 - (on ? 10 : 0);
        g.drawString(font, font.plainSubstrByWidth(tr("theme." + preset.id).getString(), nameRoom), cx + pad, ty,
                on ? JournalTheme.TEXT_ACCENT : hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM, false);
        if (on) PixelIcons.draw(g, PixelIcons.Icon.CHECK, cx + cw - pad - 7, ty + 1, JournalTheme.TEXT_ACCENT);
        String description = tr("theme." + preset.id + ".desc").getString();
        int descRoom = (int) ((cw - pad * 2) / SMALL);
        if (font.width(description) > descRoom)
            description = font.plainSubstrByWidth(description, Math.max(0, descRoom - font.width("…"))) + "…";
        small(g, Component.literal(description), cx + pad, ty + 11, JournalTheme.TEXT_FAINT);
        hits.add(new Hit(cx, cy, cw, ch, () -> {
            ConfigManager.client().appearance.theme = preset.id;
            JournalTheme.apply(preset);
            save();
        }));
    }

    /**
     * The custom preset: its miniature journal beside the eight chosen colours and an "edit" button that
     * opens the colour editor. Description and swatches give way when the card is short.
     */
    private void customCard(GuiGraphics g, int cx, int cy, int cw, int ch, boolean on, int mx, int my) {
        ClientConfig.CustomTheme colours = ConfigManager.client().appearance.custom;
        int pad = 4, previewW = (cw - pad * 3) / 2;
        int tx = cx + pad * 2 + previewW, tw = cx + cw - pad - tx;
        int bh = large ? 14 : 12, by = cy + ch - pad - bh;
        boolean editHover = inside(mx, my, tx, by, tw, bh);
        boolean hover = !on && !editHover && inside(mx, my, cx, cy, cw, ch);
        JournalTheme.box(g, cx, cy, cw, ch, on ? JournalTheme.accent(0x1E) : hover ? JournalTheme.hover(0x12) : JournalTheme.CARD,
                on ? JournalTheme.TEXT_ACCENT : hover ? JournalTheme.LINE_HOVER : JournalTheme.LINE);
        JournalTheme.preview(g, JournalTheme.custom(), cx + pad, cy + pad, previewW, ch - pad * 2);
        int ty = cy + pad + 1;
        g.drawString(font, font.plainSubstrByWidth(tr("theme.custom").getString(), tw - (on ? 10 : 0)), tx, ty,
                on ? JournalTheme.TEXT_ACCENT : hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM, false);
        if (on) PixelIcons.draw(g, PixelIcons.Icon.CHECK, cx + cw - pad - 7, ty + 1, JournalTheme.TEXT_ACCENT);
        ty += 11;
        if (by - ty >= 18) {
            small(g, Component.literal(font.plainSubstrByWidth(tr("theme.custom.desc").getString(), (int) (tw / SMALL))),
                    tx, ty, JournalTheme.TEXT_FAINT);
            ty += 9;
        }
        int swatch = Math.max(4, Math.min(8, (tw - 7) / ClientConfig.CustomTheme.SLOTS - 1));
        if (by - ty >= swatch + 3) {
            for (int slot = 0; slot < ClientConfig.CustomTheme.SLOTS; slot++) {
                int sx = tx + slot * (swatch + 1);
                JournalTheme.box(g, sx, ty, swatch, swatch, 0xFF000000 | colours.get(slot), JournalTheme.LINE_STRONG);
            }
        }
        JournalTheme.button(g, tx, by, tw, bh, JournalTheme.Button.NORMAL, editHover, false, true);
        Component edit = tr("theme.custom.edit");
        int labelW = ctlWidth(edit), iconX = tx + (tw - labelW - 10) / 2;
        PixelIcons.draw(g, PixelIcons.Icon.PENCIL, iconX, by + (bh - 7) / 2, editHover ? JournalTheme.TEXT : JournalTheme.TEXT_ACCENT);
        ctlText(g, edit, iconX + 10, by + (bh - (large ? 8 : 6)) / 2, JournalTheme.buttonText(JournalTheme.Button.NORMAL, editHover, true));
        Runnable select = () -> {
            ConfigManager.client().appearance.theme = ClientConfig.THEME_CUSTOM;
            JournalTheme.apply(JournalTheme.custom());
            save();
        };
        hits.add(new Hit(tx, by, tw, bh, () -> {
            select.run();
            minecraft.setScreen(new ThemeEditorScreen(this));
        }));
        hits.add(new Hit(cx, cy, cw, ch, select));
    }

    // ------------------------------------------------------------------ server tab

    private static final String[] DISCOVERY = {"COOK_OR_EAT", "COOK_RECIPE", "EAT_OUTPUT", "OBTAIN_OUTPUT"};
    private static final String[] SHARING = {"PERSONAL", "TEAM", "SERVER"};

    private void serverRows(GuiGraphics g, int x, int y, int w, int mx, int my) {
        Packets.SyncServerSettings s = ClientJournalState.serverSettings();
        if (s == null) { small(g, tr("server.wait"), x, y + 4, JournalTheme.TEXT_FAINT); return; }
        boolean edit = s.canEdit();
        if (!edit) { small(g, tr("server.locked"), x, y, JournalTheme.TEXT_FAINT); y += 10; }
        int mxe = edit && !s.unificationBusy() ? mx : Integer.MIN_VALUE;
        int mye = edit && !s.unificationBusy() ? my : Integer.MIN_VALUE;
        if (!edit) g.setColor(1F, 1F, 1F, 0.55F);

        y = section(g, tr("sec.food"), x, y, w);
        boolean valheim = s.foodMode().equals("valheim");
        y = segmentRow(g, tr("mode"), s.modeLocked() ? tr("mode.locked") : null, x, y, w,
                new String[]{"mode.valheim", "mode.vanilla"}, valheim ? 0 : 1, s.modeLocked() ? Integer.MIN_VALUE : mxe, mye,
                i -> send(Packets.SetServerSetting.Key.FOOD_MODE, i == 0 ? "valheim" : "vanilla"));
        boolean starsOff = s.starMode() == 0;
        if (starsOff) {
            if (edit) g.setColor(1F, 1F, 1F, 0.45F);
            y = toggleRow(g, tr("flavors"), tr("flavors.needs_stars"), x, y, w, false, Integer.MIN_VALUE, Integer.MIN_VALUE, () -> {});
            if (edit) g.setColor(1F, 1F, 1F, 1F);
        } else {
            y = followRow(g, tr("flavors"), tr("flavors.hint"), x, y, w, s.flavors(), (s.manual() & 1) != 0, mxe, mye,
                    Packets.SetServerSetting.Key.FLAVORS, Packets.SetServerSetting.Key.RESET_FLAVORS);
        }
        // Nutrition sits above the native-potion switch (user-requested order).
        y = followRow(g, tr("nutrition"), tr("nutrition.hint"), x, y, w, s.nutrition(), (s.manual() & 4) != 0, mxe, mye,
                Packets.SetServerSetting.Key.NUTRITION, Packets.SetServerSetting.Key.RESET_NUTRITION);
        y = toggleRow(g, tr("potions"), tr("potions.hint"), x, y, w, s.potions(), mxe, mye,
                () -> send(Packets.SetServerSetting.Key.POTIONS, String.valueOf(!s.potions())));
        // Both buttons get the wider label's width, so "默认" and "开" form an even pair.
        y = segmentRow(g, tr("unification"), tr(s.unificationBusy() ? "unification.applying"
                        : s.compatInstalled() ? "unification.hint" : "unification.absent"),
                x, y, w, new String[]{"unification.default", "unification.on"}, s.unification() ? 1 : 0, mxe, mye, true,
                i -> send(Packets.SetServerSetting.Key.UNIFICATION, String.valueOf(i == 1)));

        y = section(g, tr("sec.stars"), x, y + sectionGap, w);
        y = segmentRow(g, tr("stars"), tr("stars.hint"), x, y, w, new String[]{"off", "stars.sub", "stars.dish"},
                s.starMode(), mxe, mye, i -> send(Packets.SetServerSetting.Key.STAR_MODE, String.valueOf(i)));

        y = section(g, tr("sec.skills"), x, y + sectionGap, w);
        y = toggleRow(g, tr("skills.enabled"), null, x, y, w, s.skillsEnabled(), mxe, mye,
                () -> send(Packets.SetServerSetting.Key.SKILLS_ENABLED, String.valueOf(!s.skillsEnabled())));
        y = toggleRow(g, tr("skills.passive"), null, x, y, w, s.levelPassiveEnabled(), mxe, mye,
                () -> send(Packets.SetServerSetting.Key.LEVEL_PASSIVE_ENABLED, String.valueOf(!s.levelPassiveEnabled())));
        y = toggleRow(g, tr("skills.experimental"), tr("skills.experimental.hint"), x, y, w, s.experimentalFeatures(), mxe, mye,
                () -> send(Packets.SetServerSetting.Key.EXPERIMENTAL_FEATURES, String.valueOf(!s.experimentalFeatures())));

        y = section(g, tr("sec.discovery"), x, y + sectionGap, w);
        y = dropdownRow(g, tr("discovery"), null, x, y, w, "discovery." + s.discovery().toLowerCase(java.util.Locale.ROOT),
                mxe, mye, 1);
        y = dropdownRow(g, tr("sharing"), tr("sharing.hint"), x, y, w, "sharing." + s.sharing().toLowerCase(java.util.Locale.ROOT),
                mxe, mye, 2);
        y = toggleRow(g, tr("hide"), tr("hide.hint"), x, y, w, s.hideUndiscovered(), mxe, mye,
                () -> send(Packets.SetServerSetting.Key.HIDE_UNDISCOVERED, String.valueOf(!s.hideUndiscovered())));
        serverScrollMax = Math.max(0, y + serverScroll - (frameY + frameHeight - 24));
        serverScroll = Math.min(serverScroll, serverScrollMax);
        if (!edit) g.setColor(1F, 1F, 1F, 1F);
    }

    /** A setting that follows the food mode: blue "随模式", or gold "已手动修改" plus a "恢复" link. */
    private int followRow(GuiGraphics g, Component label, Component hint, int x, int y, int w, boolean on, boolean manual,
                          int mx, int my, Packets.SetServerSetting.Key key, Packets.SetServerSetting.Key reset) {
        label(g, label, hint, x, y);
        int sx = x + w - tw - 2;
        toggle(g, sx, y + (row - th) / 2, on, mx, my, () -> send(key, String.valueOf(!on)));
        int ax = sx - (large ? 8 : 6);
        int top = boxTop(y), ty = textIn(top), lineH = large ? 9 : 7;
        if (manual) {
            Component undo = tr("restore");
            int uw = ctlWidth(undo);
            ax -= uw;
            boolean hover = inside(mx, my, ax, top, uw, ctlH);
            ctlText(g, undo, ax, ty, hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM);
            if (hover) g.fill(ax, ty + lineH - 1, ax + uw, ty + lineH, JournalTheme.TEXT_DIM);
            hits.add(new Hit(ax, top, uw, ctlH, () -> send(reset, "")));
            ax -= large ? 6 : 4;
            Component tag = tr("manual");
            ax -= ctlWidth(tag);
            ctlText(g, tag, ax, ty, JournalTheme.TEXT_ACCENT);
        } else {
            Component tag = tr("follow");
            ax -= ctlWidth(tag);
            ctlText(g, tag, ax, ty, JournalTheme.ADJUSTED);
        }
        return y + row;
    }

    private void send(Packets.SetServerSetting.Key key, String value) {
        var settings = ClientJournalState.serverSettings();
        if (settings == null || !settings.canEdit() || settings.unificationBusy()) return;
        Network.toServer(new Packets.SetServerSetting(key, value));
    }

    // ------------------------------------------------------------------ widgets

    private int section(GuiGraphics g, Component title, int x, int y, int w) {
        small(g, title, x, y + 2, JournalTheme.TEXT_FAINT);
        int lineX = x + (int) Math.ceil(font.width(title) * SMALL) + 4;
        if (lineX < x + w) JournalTheme.divider(g, lineX, y + 4, x + w - lineX);
        return y + sectionHeight;
    }

    private void label(GuiGraphics g, Component label, Component hint, int x, int y) {
        g.drawString(font, label, x, y + labelOff, JournalTheme.TEXT, false);
        if (hint != null && frameWidth >= 400) {
            int hintWidth = Math.max(0, frameWidth - PAD * 2 - font.width(label) - 155);
            small(g, Component.literal(font.plainSubstrByWidth(hint.getString(), (int) (hintWidth / SMALL))),
                    x + font.width(label) + 5, y + labelOff + 1, JournalTheme.TEXT_FAINT);
        }
    }

    private int toggleRow(GuiGraphics g, Component label, Component hint, int x, int y, int w, boolean on,
                          int mx, int my, Runnable action) {
        label(g, label, hint, x, y);
        toggle(g, x + w - tw - 2, y + (row - th) / 2, on, mx, my, action);
        return y + row;
    }

    /** The journal's small pill switch; the hit box is a little larger than the pill. */
    private void toggle(GuiGraphics g, int sx, int sy, boolean on, int mx, int my, Runnable action) {
        boolean hover = inside(mx, my, sx - 2, sy - 2, tw + 4, th + 4);
        JournalTheme.toggle(g, sx, sy, tw, th, on, hover);
        hits.add(new Hit(sx - 2, sy - 2, tw + 4, th + 4, action));
    }

    private void chip(GuiGraphics g, Component text, int cx, int cy, int cw, boolean on, int mx, int my, Runnable action) {
        boolean hover = inside(mx, my, cx, cy, cw, ctlH);
        JournalTheme.chip(g, cx, cy, cw, ctlH, on, hover, JournalTheme.TEXT_ACCENT);
        ctlText(g, text, cx + ctlPad / 2, textIn(cy), on ? JournalTheme.TEXT_ACCENT : hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM);
        hits.add(new Hit(cx, cy, cw, ctlH, action));
    }

    /** Joined buttons on the right; the chosen one is filled with the accent. */
    private int segmentRow(GuiGraphics g, Component label, Component hint, int x, int y, int w, String[] keys, int current,
                           int mx, int my, java.util.function.IntConsumer pick) {
        return segmentRow(g, label, hint, x, y, w, keys, current, mx, my, false, pick);
    }

    /**
     * {@code equal} gives every button the widest label's width, so a two-word pair like
     * 默认 / 开 reads as one control instead of two differently sized boxes.
     */
    private int segmentRow(GuiGraphics g, Component label, Component hint, int x, int y, int w, String[] keys, int current,
                           int mx, int my, boolean equal, java.util.function.IntConsumer pick) {
        label(g, label, hint, x, y);
        int[] widths = new int[keys.length];
        int total = 0, widest = 0;
        int top = boxTop(y);
        for (int i = 0; i < keys.length; i++) {
            widths[i] = ctlWidth(tr(keys[i])) + ctlPad;
            widest = Math.max(widest, widths[i]);
        }
        if (equal) for (int i = 0; i < keys.length; i++) widths[i] = widest;
        for (int i = 0; i < keys.length; i++) total += widths[i] - 1;
        int start = x + w - total - 1;
        // One track for the whole control; neighbouring cells share their edge pixel.
        JournalTheme.box(g, start, top, total + 1, ctlH, JournalTheme.INSET, JournalTheme.LINE_STRONG);
        int sx = start;
        for (int i = 0; i < keys.length; i++) {
            boolean on = i == current;
            boolean hover = !on && inside(mx, my, sx, top, widths[i], ctlH);
            if (on) JournalTheme.rounded(g, sx + 1, top + 1, widths[i] - 2, ctlH - 2, JournalTheme.TEXT_ACCENT);
            else if (hover) JournalTheme.rounded(g, sx + 1, top + 1, widths[i] - 2, ctlH - 2, JournalTheme.hover(0x18));
            if (i > 0 && !on && i - 1 != current)
                g.fill(sx, top + 2, sx + 1, top + ctlH - 2, JournalTheme.LINE);
            // Centre the caption in its cell: with the equal-width pair the narrower label
            // ("开") would otherwise sit at the left edge of a box sized for "默认".
            int labelW = ctlWidth(tr(keys[i]));
            ctlText(g, tr(keys[i]), sx + (widths[i] - labelW) / 2, textIn(top),
                    on ? JournalTheme.TEXT_ON_ACCENT : hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM);
            int index = i;
            if (!on && mx != Integer.MIN_VALUE) hits.add(new Hit(sx, top, widths[i], ctlH, () -> pick.accept(index)));
            sx += widths[i] - 1;
        }
        return y + row;
    }

    private int dropdownRow(GuiGraphics g, Component label, Component hint, int x, int y, int w, String valueKey,
                            int mx, int my, int menu) {
        label(g, label, hint, x, y);
        int dw = Math.max(large ? 96 : 74, ctlWidth(tr(valueKey)) + ctlPad + 12), dx = x + w - dw, by = boxTop(y);
        boolean hover = inside(mx, my, dx, by, dw, ctlH);
        boolean open = openMenu == menu;
        JournalTheme.box(g, dx, by, dw, ctlH, hover || open ? JournalTheme.SURFACE_HIGH : JournalTheme.SURFACE,
                open ? JournalTheme.TEXT_ACCENT : hover ? JournalTheme.LINE_HOVER : JournalTheme.LINE_STRONG);
        ctlText(g, tr(valueKey), dx + ctlPad / 2, textIn(by), JournalTheme.TEXT);
        ctlText(g, Component.literal("▾"), dx + dw - (large ? 10 : 8), textIn(by), open ? JournalTheme.TEXT_ACCENT : JournalTheme.TEXT_FAINT);
        int top = by + ctlH;
        hits.add(new Hit(dx, by, dw, ctlH, () -> {
            openMenu = openMenu == menu ? 0 : menu;
            menuX = dx; menuY = top; menuW = dw;
        }));
        return y + row;
    }

    /** The open dropdown's options, drawn above everything; its hits are checked first. */
    private final List<Hit> menuHits = new ArrayList<>();

    private void renderMenu(GuiGraphics g, int mx, int my) {
        menuHits.clear();
        Packets.SyncServerSettings s = ClientJournalState.serverSettings();
        if (s == null || !s.canEdit()) { openMenu = 0; return; }
        String[] values = openMenu == 1 ? DISCOVERY : SHARING;
        String current = openMenu == 1 ? s.discovery() : s.sharing();
        String prefix = openMenu == 1 ? "discovery." : "sharing.";
        Packets.SetServerSetting.Key key = openMenu == 1 ? Packets.SetServerSetting.Key.DISCOVERY : Packets.SetServerSetting.Key.SHARING;
        int item = large ? 14 : 11;
        int h = values.length * item + 2;
        int top = menuY + h > frameY + frameHeight - 2 ? menuY - ctlH - h : menuY;
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        JournalTheme.shadow(g, menuX, top, menuW, h);
        JournalTheme.box(g, menuX, top, menuW, h, JournalTheme.SURFACE, JournalTheme.LINE_STRONG);
        for (int i = 0; i < values.length; i++) {
            int ry = top + 1 + i * item;
            boolean on = values[i].equals(current);
            boolean hover = inside(mx, my, menuX + 1, ry, menuW - 2, item);
            if (on) JournalTheme.selectedRow(g, menuX + 1, ry, menuW - 2, item);
            else if (hover) JournalTheme.hoverRow(g, menuX + 1, ry, menuW - 2, item);
            ctlText(g, tr(prefix + values[i].toLowerCase(java.util.Locale.ROOT)), menuX + 5, ry + 3,
                    on ? JournalTheme.TEXT_ACCENT : hover ? JournalTheme.TEXT : JournalTheme.TEXT_DIM);
            String value = values[i];
            menuHits.add(new Hit(menuX + 1, ry, menuW - 2, item, () -> { send(key, value); openMenu = 0; }));
        }
        g.pose().popPose();
    }

    private void small(GuiGraphics g, Component text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(SMALL, SMALL, 1F);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    private void save() {
        saveAfter=System.nanoTime()+250_000_000L;
    }
    @Override public void tick(){
        super.tick();
        if(saveAfter!=0&&System.nanoTime()>=saveAfter)flushSettings();
    }
    private void flushSettings(){
        if(saveAfter!=0){saveAfter=0;ConfigManager.saveClient(ConfigManager.client());}
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double amount) {
        if (!serverTab || serverScrollMax == 0 || amount == 0 || !inside(mx, my, frameX, frameY + 27, frameWidth, frameHeight - 51)) return false;
        serverScroll = Math.max(0, Math.min(serverScrollMax, serverScroll + (amount < 0 ? row : -row)));
        openMenu = 0;
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        if (openMenu != 0) {
            for (Hit hit : menuHits) if (hit.contains(mouseX, mouseY)) { CuisineUiSoundCompat.click(); hit.action().run(); return true; }
            openMenu = 0;
            return true;
        }
        for (Hit hit : hits) {
            if (hit.contains(mouseX, mouseY)) {
                CuisineUiSoundCompat.click();
                hit.action().run();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (openMenu != 0) { openMenu = 0; return true; }
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void removed() {
        flushSettings();
        super.removed();
    }

    @Override
    public void onClose() {
        save();
        if (minecraft != null) minecraft.setScreen(parent);
    }
}
