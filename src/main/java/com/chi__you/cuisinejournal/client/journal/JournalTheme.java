package com.chi__you.cuisinejournal.client.journal;

import com.chi__you.cuisinejournal.config.ClientConfig;
import com.chi__you.cuisinejournal.config.ConfigManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;

/**
 * The journal's colour presets and code-drawn surfaces (panels, cards, bars, controls).
 *
 * <p>Every colour the journal draws comes from here. The public fields hold the active
 * preset: {@link #apply} rewrites them in place, so a preset picked in the settings repaints
 * every screen, HUD and side panel on the next frame without rebuilding any widget.</p>
 *
 * <p>Surfaces are fills and one-pixel lines. Corners are cut by a pixel (two on large
 * panels), which reads as softly rounded at every GUI scale without shipping textures.</p>
 */
public final class JournalTheme {

    private JournalTheme() {
    }

    // ------------------------------------------------------------------ active colours

    public static int PANEL_TOP, PANEL_BOTTOM, PANEL_BORDER, PANEL_HIGHLIGHT;
    public static int SIDEBAR_TOP, SIDEBAR_BOTTOM;
    /** Raised controls (buttons, steppers, chips) and their hover state. */
    public static int SURFACE, SURFACE_HIGH;
    /** Recessed containers (detail panes, lists), input fields and focused input fields. */
    public static int WELL, INSET, INSET_DEEP;
    /** Quiet separators, control borders, hovered control borders. */
    public static int LINE, LINE_STRONG, LINE_HOVER;
    /** Translucent cards laid on the panel: resting, hovered, selected. */
    public static int CARD, CARD_HOVER, CARD_SELECTED;

    public static int TEXT, TEXT_DIM, TEXT_FAINT, TEXT_DISABLED;
    public static int TEXT_ACCENT, ACCENT_DEEP, ACCENT_MUTED, TEXT_ON_ACCENT;
    /** Primary buttons: fill, hover fill, border and label. */
    public static int PRIMARY, PRIMARY_HOVER, PRIMARY_BORDER, PRIMARY_TEXT;
    public static int TEXT_GOOD, GOOD_MUTED, GOOD_DEEP;
    public static int DISCOVERY, DANGER, DANGER_FILL, ADJUSTED, PERFECT, STAR_EMPTY;
    public static int EDIT_TINT, MASK;

    public static int BAR_TRACK, BAR_FILL_START, BAR_FILL_END, BAR_MASTERED_START, BAR_MASTERED_END;
    public static int DIVIDER;

    // ------------------------------------------------------------------ presets

    /**
     * One complete colour set. Presets name a handful of base colours and derive the rest,
     * so every preset keeps the same contrast steps between text tiers and surfaces.
     */
    public static final class Palette {
        public final String id;
        final boolean light;
        int panelTop, panelBottom, panelBorder, panelHighlight, sidebarTop, sidebarBottom;
        int surface, surfaceHigh, well, inset, insetDeep, line, lineStrong, lineHover;
        int card, cardHover, cardSelected;
        int text, textDim, textFaint, textDisabled;
        int accent, accentDeep, accentMuted, onAccent, primary, primaryHover, primaryBorder, primaryText;
        int good, goodMuted, goodDeep, discovery, danger, dangerFill, adjusted, perfect, starEmpty;
        int editTint, mask, barTrack, barMasteredStart, barMasteredEnd, divider;
        /** RGB and strength of hover lifts and shade washes; the light preset darkens gently instead. */
        int liftRgb, shadeRgb, shadowRgb;
        float liftScale = 1F, shadeScale = 1F, shadowScale = 1F;

        private Palette(String id, boolean light) {
            this.id = id;
            this.light = light;
        }
    }

    private static final int BLACK = 0x000000, WHITE = 0xFFFFFF;

    /** Dark presets: surfaces step towards the text colour, wells sink towards black. */
    private static Palette dark(String id, int bg, int text, int accent, int good, int danger,
                                int adjusted, int perfect, int discovery) {
        Palette p = new Palette(id, false);
        p.panelTop = alpha(0xF5, mix(bg, text, 0.04F));
        p.panelBottom = alpha(0xF5, bg);
        p.panelBorder = opaque(mix(bg, text, 0.17F));
        p.panelHighlight = alpha(0x12, text);
        p.sidebarTop = alpha(0xF5, mix(bg, BLACK, 0.14F));
        p.sidebarBottom = alpha(0xF5, mix(bg, BLACK, 0.22F));
        p.surface = opaque(mix(bg, text, 0.075F));
        p.surfaceHigh = opaque(mix(bg, text, 0.14F));
        p.well = opaque(mix(bg, BLACK, 0.26F));
        p.inset = opaque(mix(bg, BLACK, 0.42F));
        p.insetDeep = opaque(mix(bg, BLACK, 0.58F));
        p.line = opaque(mix(bg, text, 0.12F));
        p.lineStrong = opaque(mix(bg, text, 0.2F));
        p.lineHover = opaque(mix(bg, text, 0.36F));
        p.card = alpha(0x0E, text);
        p.cardHover = alpha(0x1C, text);
        p.cardSelected = alpha(0x2A, accent);
        p.text = opaque(text);
        p.textDim = opaque(mix(text, bg, 0.33F));
        p.textFaint = opaque(mix(text, bg, 0.55F));
        p.textDisabled = opaque(mix(text, bg, 0.72F));
        p.accent = opaque(accent);
        p.accentDeep = opaque(mix(accent, BLACK, 0.24F));
        p.accentMuted = opaque(mix(accent, bg, 0.42F));
        p.onAccent = opaque(mix(bg, BLACK, 0.35F));
        p.primary = p.accent;
        p.primaryHover = opaque(mix(accent, WHITE, 0.16F));
        p.primaryBorder = p.accent;
        p.primaryText = p.onAccent;
        p.good = opaque(good);
        p.goodMuted = opaque(mix(good, bg, 0.2F));
        p.goodDeep = opaque(mix(good, BLACK, 0.32F));
        p.discovery = opaque(discovery);
        p.danger = opaque(danger);
        p.dangerFill = alpha(0x33, danger);
        p.adjusted = opaque(adjusted);
        p.perfect = opaque(perfect);
        p.starEmpty = opaque(mix(bg, text, 0.2F));
        p.editTint = alpha(0x80, accent);
        p.mask = alpha(0xB0, mix(bg, BLACK, 0.55F));
        p.barTrack = opaque(mix(bg, BLACK, 0.4F));
        p.barMasteredStart = opaque(good);
        p.barMasteredEnd = opaque(mix(good, BLACK, 0.3F));
        p.divider = alpha(0x1E, text);
        p.liftRgb = text & WHITE;
        p.shadeRgb = BLACK;
        p.shadowRgb = BLACK;
        return p;
    }

    /** The light preset: paper surfaces, white fields, dark ink; hovers and shades darken softly. */
    private static Palette light(String id, int bg, int text, int accent, int good, int danger,
                                 int adjusted, int perfect, int discovery) {
        Palette p = new Palette(id, true);
        p.panelTop = alpha(0xF8, mix(bg, WHITE, 0.3F));
        p.panelBottom = alpha(0xF8, bg);
        p.panelBorder = opaque(mix(bg, text, 0.28F));
        p.panelHighlight = alpha(0x90, WHITE);
        p.sidebarTop = alpha(0xF8, mix(bg, text, 0.045F));
        p.sidebarBottom = alpha(0xF8, mix(bg, text, 0.075F));
        p.surface = opaque(mix(bg, WHITE, 0.62F));
        p.surfaceHigh = opaque(mix(bg, WHITE, 0.9F));
        p.well = opaque(mix(bg, WHITE, 0.42F));
        p.inset = opaque(mix(bg, WHITE, 0.8F));
        p.insetDeep = opaque(WHITE);
        p.line = opaque(mix(bg, text, 0.15F));
        p.lineStrong = opaque(mix(bg, text, 0.26F));
        p.lineHover = opaque(mix(bg, text, 0.45F));
        p.card = alpha(0x9A, WHITE);
        p.cardHover = alpha(0xF0, WHITE);
        p.cardSelected = alpha(0x2A, accent);
        p.text = opaque(text);
        p.textDim = opaque(mix(text, bg, 0.27F));
        p.textFaint = opaque(mix(text, bg, 0.44F));
        p.textDisabled = opaque(mix(text, bg, 0.64F));
        p.accent = opaque(accent);
        p.accentDeep = opaque(mix(accent, BLACK, 0.2F));
        p.accentMuted = opaque(mix(accent, bg, 0.4F));
        p.onAccent = opaque(mix(bg, WHITE, 0.75F));
        p.primary = p.accent;
        p.primaryHover = opaque(mix(accent, BLACK, 0.12F));
        p.primaryBorder = p.accent;
        p.primaryText = p.onAccent;
        p.good = opaque(good);
        p.goodMuted = opaque(mix(good, bg, 0.12F));
        p.goodDeep = opaque(mix(good, bg, 0.28F));
        p.discovery = opaque(discovery);
        p.danger = opaque(danger);
        p.dangerFill = alpha(0x26, danger);
        p.adjusted = opaque(adjusted);
        p.perfect = opaque(perfect);
        p.starEmpty = opaque(mix(bg, text, 0.22F));
        p.editTint = alpha(0x99, accent);
        p.mask = alpha(0x6C, mix(text, BLACK, 0.2F));
        p.barTrack = opaque(mix(bg, text, 0.13F));
        p.barMasteredStart = opaque(mix(good, WHITE, 0.18F));
        p.barMasteredEnd = opaque(good);
        p.divider = alpha(0x26, text);
        p.liftRgb = text & WHITE;
        p.liftScale = 0.42F;
        p.shadeRgb = text & WHITE;
        p.shadeScale = 0.4F;
        p.shadowRgb = mix(text, BLACK, 0.4F) & WHITE;
        p.shadowScale = 0.6F;
        return p;
    }

    /** 暖炭: warm charcoal with apricot accents. */
    private static Palette ember() {
        return dark(ClientConfig.THEME_EMBER, 0x1F1D1B, 0xF2EDE6, 0xF4A462, 0x95D07C, 0xF0705F,
                0x82B6EC, 0xD09CFF, 0xE9D5B0);
    }

    /** 夜幕: deep navy with periwinkle; cyan marks adjusted values so they never read as the accent. */
    private static Palette midnight() {
        return dark(ClientConfig.THEME_MIDNIGHT, 0x171B26, 0xE6EAF4, 0x7FA8FF, 0x86D6A4, 0xF47C8C,
                0x6FD3E8, 0xC5A3FF, 0xCBD5EE);
    }

    /** 抹茶: green-black with matcha; "good" is a mint teal so completion stays distinct from the accent. */
    private static Palette matcha() {
        return dark(ClientConfig.THEME_MATCHA, 0x191F1A, 0xE9F0E3, 0xA9D46F, 0x6CD3B6, 0xF27E6B,
                0x86C0EA, 0xCFA8F4, 0xE2E4C2);
    }

    /** 莓果: plum with rose pink; danger leans orange so it never reads as the accent. */
    private static Palette berry() {
        return dark(ClientConfig.THEME_BERRY, 0x211920, 0xF6EAF1, 0xFF8FB6, 0x8FD6A0, 0xFF6E57,
                0x8FB8F3, 0xC9A2FF, 0xF2D9CB);
    }

    /** 羊皮纸: warm paper, dark ink and terracotta. */
    private static Palette parchment() {
        return light(ClientConfig.THEME_PARCHMENT, 0xF1E8D9, 0x3B2F25, 0xA9481F, 0x3F7A2C, 0xBE3A2B,
                0x2E6CA3, 0x8A4CC2, 0x8C6A3B);
    }

    /** 经典: the original warm wood and gold, value for value. The default. */
    private static Palette classic() {
        Palette p = dark(ClientConfig.THEME_CLASSIC, 0x201811, 0xF3E6D0, 0xE8A93C, 0x8FBF5E, 0xD9634C,
                0x7FA7C9, 0xD08CFF, 0xD9C4A0);
        p.panelTop = 0xF22B2119; p.panelBottom = 0xF2201811; p.panelBorder = 0xFF5C4632;
        p.panelHighlight = 0x22FFE9C7; p.sidebarTop = 0xF2231A13; p.sidebarBottom = 0xF21B140E;
        p.surface = 0xFF1B140E; p.surfaceHigh = 0xFF2A2018; p.well = 0xFF140F0A;
        p.inset = 0xFF0A0705; p.insetDeep = 0xFF050302;
        p.line = 0xFF3A2C1F; p.lineStrong = 0xFF4A3A2A; p.lineHover = 0xFF6A563C;
        p.card = 0x40000000; p.cardHover = 0x66FFE9C7; p.cardSelected = 0x33E8A93C;
        p.textDim = 0xFFA79279; p.textFaint = 0xFF6E6153; p.textDisabled = 0xFF4E443A;
        p.accentDeep = 0xFFC4762A; p.accentMuted = 0xFFB89452; p.onAccent = 0xFF1A1208;
        p.primary = 0xFF4A3418; p.primaryHover = 0xFF6B4A1C; p.primaryText = 0xFFF3E6D0;
        p.goodMuted = 0xFF86A862; p.goodDeep = 0xFF6F9147; p.starEmpty = 0xFF4A3E33;
        p.mask = 0xB0000000; p.barTrack = 0xFF120D09;
        p.barMasteredStart = 0xFF9BD35E; p.barMasteredEnd = 0xFF5E9433;
        p.divider = 0x33FFE9C7; p.liftRgb = 0xFFE9C7;
        return p;
    }

    /** Settings order; the first is the default and the fallback for unknown ids. */
    public static final List<Palette> PRESETS = List.of(classic(), ember(), midnight(), matcha(), berry(), parchment());

    private static Palette active;

    static {
        apply(PRESETS.get(0));
    }

    public static Palette palette(String id) {
        for (Palette palette : PRESETS) if (palette.id.equals(id)) return palette;
        return PRESETS.get(0);
    }

    public static Palette active() { return active; }
    public static boolean light() { return active.light; }

    /** Follows the configured preset (settings, edited config file). Cheap enough to call every frame. */
    public static void sync() {
        ClientConfig.Appearance appearance = ConfigManager.client().appearance;
        String wanted = appearance == null ? ClientConfig.THEME_CLASSIC : appearance.theme;
        Palette next = ClientConfig.THEME_CUSTOM.equals(wanted) ? custom() : active.id.equals(wanted) ? active : palette(wanted);
        if (next != active) apply(next);
    }

    private static final ClientConfig.CustomTheme DEFAULT_CUSTOM = new ClientConfig.CustomTheme();
    private static Palette customCache;
    private static ClientConfig.CustomTheme customSource;
    private static int customRevision;

    /** The custom preset from the configured colours, rebuilt only after they change. */
    public static Palette custom() {
        ClientConfig.Appearance appearance = ConfigManager.client().appearance;
        ClientConfig.CustomTheme colours = appearance == null || appearance.custom == null ? DEFAULT_CUSTOM : appearance.custom;
        if (customCache == null || colours != customSource || colours.revision() != customRevision) {
            customSource = colours;
            customRevision = colours.revision();
            customCache = custom(colours);
        }
        return customCache;
    }

    /**
     * A preset derived from the eight chosen colours exactly as the built-in ones are; a light background
     * takes the light derivation. The ink on accent fills is whichever of a dark and a light tone reads
     * better on the chosen accent, since any colour can be picked.
     */
    public static Palette custom(ClientConfig.CustomTheme colours) {
        int bg = colours.get(ClientConfig.CustomTheme.BACKGROUND), text = colours.get(ClientConfig.CustomTheme.TEXT);
        int accent = colours.get(ClientConfig.CustomTheme.ACCENT), good = colours.get(ClientConfig.CustomTheme.GOOD);
        int danger = colours.get(ClientConfig.CustomTheme.DANGER), adjusted = colours.get(ClientConfig.CustomTheme.ADJUSTED);
        int perfect = colours.get(ClientConfig.CustomTheme.PERFECT), secondary = colours.get(ClientConfig.CustomTheme.SECONDARY);
        Palette p = luminance(bg) >= 0.5F
                ? light(ClientConfig.THEME_CUSTOM, bg, text, accent, good, danger, adjusted, perfect, secondary)
                : dark(ClientConfig.THEME_CUSTOM, bg, text, accent, good, danger, adjusted, perfect, secondary);
        int darkInk = opaque(mix(0xFF000000 | (luminance(bg) < luminance(text) ? bg : text), 0xFF000000, 0.45F));
        int lightInk = opaque(mix(0xFF000000 | (luminance(bg) < luminance(text) ? text : bg), 0xFFFFFFFF, 0.6F));
        p.onAccent = p.primaryText = contrast(darkInk, p.accent) >= contrast(lightInk, p.accent) ? darkInk : lightInk;
        return p;
    }

    /** A preset's eight base colours (RGB) in {@link ClientConfig.CustomTheme} slot order, to start a custom one from. */
    public static int[] colours(Palette p) {
        return new int[]{p.accent & WHITE, p.discovery & WHITE, p.panelBottom & WHITE, p.text & WHITE,
                p.good & WHITE, p.danger & WHITE, p.adjusted & WHITE, p.perfect & WHITE};
    }

    /** WCAG contrast ratio of two colours (alpha ignored), from 1 to 21. */
    public static double contrast(int a, int b) {
        double x = relativeLuminance(a), y = relativeLuminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    private static double relativeLuminance(int c) {
        return 0.2126 * linear(c >> 16 & 255) + 0.7152 * linear(c >> 8 & 255) + 0.0722 * linear(c & 255);
    }

    private static double linear(int channel) {
        double s = channel / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    public static void apply(Palette p) {
        active = p;
        PANEL_TOP = p.panelTop; PANEL_BOTTOM = p.panelBottom; PANEL_BORDER = p.panelBorder; PANEL_HIGHLIGHT = p.panelHighlight;
        SIDEBAR_TOP = p.sidebarTop; SIDEBAR_BOTTOM = p.sidebarBottom;
        SURFACE = p.surface; SURFACE_HIGH = p.surfaceHigh; WELL = p.well; INSET = p.inset; INSET_DEEP = p.insetDeep;
        LINE = p.line; LINE_STRONG = p.lineStrong; LINE_HOVER = p.lineHover;
        CARD = p.card; CARD_HOVER = p.cardHover; CARD_SELECTED = p.cardSelected;
        TEXT = p.text; TEXT_DIM = p.textDim; TEXT_FAINT = p.textFaint; TEXT_DISABLED = p.textDisabled;
        TEXT_ACCENT = p.accent; ACCENT_DEEP = p.accentDeep; ACCENT_MUTED = p.accentMuted; TEXT_ON_ACCENT = p.onAccent;
        PRIMARY = p.primary; PRIMARY_HOVER = p.primaryHover; PRIMARY_BORDER = p.primaryBorder; PRIMARY_TEXT = p.primaryText;
        TEXT_GOOD = p.good; GOOD_MUTED = p.goodMuted; GOOD_DEEP = p.goodDeep;
        DISCOVERY = p.discovery; DANGER = p.danger; DANGER_FILL = p.dangerFill; ADJUSTED = p.adjusted;
        PERFECT = p.perfect; STAR_EMPTY = p.starEmpty; EDIT_TINT = p.editTint; MASK = p.mask;
        BAR_TRACK = p.barTrack; BAR_FILL_START = p.accent; BAR_FILL_END = p.accentDeep;
        BAR_MASTERED_START = p.barMasteredStart; BAR_MASTERED_END = p.barMasteredEnd;
        DIVIDER = p.divider;
    }

    // ------------------------------------------------------------------ colour helpers

    public static int accent(int alpha) { return withAlpha(TEXT_ACCENT, alpha); }
    public static int good(int alpha) { return withAlpha(TEXT_GOOD, alpha); }
    public static int danger(int alpha) { return withAlpha(DANGER, alpha); }
    public static int adjusted(int alpha) { return withAlpha(ADJUSTED, alpha); }

    /** A hover / raise overlay: light on the dark presets, a soft ink wash on the light one. */
    public static int hover(int alpha) { return withAlpha(active.liftRgb, Math.round(alpha * active.liftScale)); }

    /** A sink overlay, darker than whatever lies under it. */
    public static int shade(int alpha) { return withAlpha(active.shadeRgb, Math.round(alpha * active.shadeScale)); }

    /** Washes towards a card's colour, for dimming icons that sit on a {@link #CARD}. */
    public static int cardWash(int alpha) { return withAlpha(over(PANEL_BOTTOM, CARD), alpha); }

    /** The opaque colour a translucent {@code overlay} produces on top of {@code base}. */
    public static int over(int base, int overlay) {
        return mix(base | 0xFF000000, overlay | 0xFF000000, (overlay >>> 24) / 255F);
    }

    public static int withAlpha(int color, int alpha) {
        return Math.max(0, Math.min(255, alpha)) << 24 | color & WHITE;
    }

    /** Linear blend of two ARGB colours, alpha included. */
    public static int mix(int from, int to, float t) {
        float k = Math.max(0F, Math.min(1F, t));
        int a = Math.round((from >>> 24) + ((to >>> 24) - (from >>> 24)) * k);
        int r = Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * k);
        int g = Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * k);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * k);
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static int alpha(int alpha, int rgb) { return withAlpha(rgb, alpha); }
    private static int opaque(int rgb) { return 0xFF000000 | rgb & WHITE; }

    private static float luminance(int color) {
        return ((color >> 16 & 255) * 0.299F + (color >> 8 & 255) * 0.587F + (color & 255) * 0.114F) / 255F;
    }

    /** Text colour for a line inside a vanilla tooltip, whose background stays dark in every preset. */
    public static int tip(int color) {
        if (!active.light || luminance(color) >= 0.5F) return color;
        return mix(0xFF000000 | color, 0xFFFFFFFF, 0.55F);
    }

    /** Tooltip lines with every styled colour passed through {@link #tip(int)}; unchanged on dark presets. */
    public static List<Component> tip(List<Component> lines) {
        if (!active.light || lines == null) return lines;
        List<Component> result = new ArrayList<>(lines.size());
        for (Component line : lines) result.add(recolor(line, JournalTheme::tip));
        return result;
    }

    /**
     * Panel text coloured for the dark tooltip (food bars, effect lines). On the light preset pale
     * colours are deepened so they stay readable on paper; icon-font glyphs keep their own colour.
     */
    public static Component legible(Component text) {
        if (!active.light) return text;
        return recolor(text, color -> {
            if (luminance(color) < 0.5F) return color;
            int max = Math.max(color >> 16 & 255, Math.max(color >> 8 & 255, color & 255));
            int min = Math.min(color >> 16 & 255, Math.min(color >> 8 & 255, color & 255));
            if (max - min < 40) return luminance(color) > 0.8F ? TEXT : TEXT_DIM;
            return mix(0xFF000000 | color, 0xFF000000, 0.45F);
        });
    }

    private static Component recolor(Component text, IntUnaryOperator map) {
        MutableComponent result = Component.empty();
        text.visit((style, part) -> {
            TextColor color = style.getColor();
            boolean glyphs = !Style.DEFAULT_FONT.equals(style.getFont());
            Style next = color == null || glyphs ? style : style.withColor(map.applyAsInt(color.getValue()) & WHITE);
            result.append(Component.literal(part).withStyle(next));
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    // ------------------------------------------------------------------ surfaces

    /** A large surface (screen frame, modal, menu): soft shadow, gradient body, 2px corners, lit top edge. */
    public static void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        sync();
        if (width < 6 || height < 6) {
            graphics.fill(x, y, x + width, y + height, PANEL_BOTTOM);
            return;
        }
        shadow(graphics, x, y, width, height);
        graphics.fill(x + 2, y + 1, x + width - 2, y + 2, PANEL_TOP);
        graphics.fillGradient(x + 1, y + 2, x + width - 1, y + height - 2, PANEL_TOP, PANEL_BOTTOM);
        graphics.fill(x + 2, y + height - 2, x + width - 2, y + height - 1, PANEL_BOTTOM);
        ring(graphics, x, y, width, height, PANEL_BORDER);
        graphics.fill(x + 2, y + 1, x + width - 2, y + 2, PANEL_HIGHLIGHT);
    }

    /** Three fading rings under a panel, offset a pixel down as if lit from above. */
    public static void shadow(GuiGraphics graphics, int x, int y, int width, int height) {
        int[] alphas = {0x38, 0x1E, 0x0C};
        for (int i = 0; i < alphas.length; i++) {
            int k = i + 1;
            ring(graphics, x - k, y - k + 1, width + k * 2, height + k * 2,
                    withAlpha(active.shadowRgb, Math.round(alphas[i] * active.shadowScale)));
        }
    }

    /** The outline of a rectangle with 2px corners. */
    public static void ring(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        if (width < 6 || height < 6) {
            outline(graphics, x, y, width, height, colour);
            return;
        }
        graphics.fill(x + 2, y, x + width - 2, y + 1, colour);
        graphics.fill(x + 2, y + height - 1, x + width - 2, y + height, colour);
        graphics.fill(x, y + 2, x + 1, y + height - 2, colour);
        graphics.fill(x + width - 1, y + 2, x + width, y + height - 2, colour);
        graphics.fill(x + 1, y + 1, x + 2, y + 2, colour);
        graphics.fill(x + width - 2, y + 1, x + width - 1, y + 2, colour);
        graphics.fill(x + 1, y + height - 2, x + 2, y + height - 1, colour);
        graphics.fill(x + width - 2, y + height - 2, x + width - 1, y + height - 1, colour);
    }

    /** Translucent HUD surface with 2px rounded corners and a full border, drawn without overlap. */
    public static void floatingPanel(GuiGraphics graphics, int x, int y, int width, int height, int fill, int border) {
        if (width < 6 || height < 6) {
            box(graphics, x, y, width, height, fill, border);
            return;
        }
        graphics.fill(x + 2, y + 1, x + width - 2, y + 2, fill);
        graphics.fill(x + 1, y + 2, x + width - 1, y + height - 2, fill);
        graphics.fill(x + 2, y + height - 2, x + width - 2, y + height - 1, fill);
        ring(graphics, x, y, width, height, border);
    }

    /** The navigation column; its bottom-left pixel is left out so the frame's corner stays round. */
    public static void sidebar(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fillGradient(x, y, x + width, y + height - 1, SIDEBAR_TOP, SIDEBAR_BOTTOM);
        graphics.fill(x + 1, y + height - 1, x + width, y + height, SIDEBAR_BOTTOM);
        graphics.fill(x + width - 1, y, x + width, y + height, LINE);
    }

    /** Square one-pixel outline. */
    public static void border(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        graphics.fill(x, y, x + width, y + 1, colour);
        graphics.fill(x, y + height - 1, x + width, y + height, colour);
        graphics.fill(x, y, x + 1, y + height, colour);
        graphics.fill(x + width - 1, y, x + width, y + height, colour);
    }

    /** Fill with the four corner pixels left out, drawn without overlap so translucent colours stay even. */
    public static void rounded(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        if (width <= 0 || height <= 0) return;
        if (width < 3 || height < 3) {
            graphics.fill(x, y, x + width, y + height, colour);
            return;
        }
        graphics.fill(x + 1, y, x + width - 1, y + height, colour);
        graphics.fill(x, y + 1, x + 1, y + height - 1, colour);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, colour);
    }

    /** One-pixel outline with the corner pixels left out. */
    public static void outline(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        if (width < 3 || height < 3) {
            border(graphics, x, y, width, height, colour);
            return;
        }
        graphics.fill(x + 1, y, x + width - 1, y + 1, colour);
        graphics.fill(x + 1, y + height - 1, x + width - 1, y + height, colour);
        graphics.fill(x, y + 1, x + 1, y + height - 1, colour);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, colour);
    }

    /** Rounded fill inside a rounded outline. */
    public static void box(GuiGraphics graphics, int x, int y, int width, int height, int fill, int border) {
        if (width < 3 || height < 3) {
            graphics.fill(x, y, x + width, y + height, fill);
            return;
        }
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, fill);
        outline(graphics, x, y, width, height, border);
    }

    /** A recessed container: detail panes, lists, tool bars. */
    public static void well(GuiGraphics graphics, int x, int y, int width, int height) {
        box(graphics, x, y, width, height, WELL, LINE);
    }

    /** Text field background; {@code focused} lights the border with the accent. */
    public static void field(GuiGraphics graphics, int x, int y, int width, int height,
                             boolean focused, boolean hovered) {
        box(graphics, x, y, width, height, focused ? INSET_DEEP : INSET,
                focused ? TEXT_ACCENT : hovered ? LINE_HOVER : LINE_STRONG);
    }

    /** Overview and tracking headings sit on the same baseline above their rule. */
    public static void ruledHeading(GuiGraphics g, Font font, Component title, int x, int ruleY, int width) {
        g.pose().pushPose();
        g.pose().translate(x, ruleY - 10, 0);
        g.pose().scale(10F / 9F, 10F / 9F, 1F);
        g.drawString(font, title.copy().withStyle(style -> style.withBold(true)), 0, 0, TEXT_ACCENT, false);
        g.pose().popPose();
        divider(g, x, ruleY, width);
    }

    public static void divider(GuiGraphics graphics, int x, int y, int width) {
        graphics.fill(x, y, x + width, y + 1, DIVIDER);
    }

    /** A card on the panel. Selected cards carry a short accent bar on their left edge. */
    public static void card(GuiGraphics graphics, int x, int y, int width, int height,
                            boolean hovered, boolean selected) {
        rounded(graphics, x, y, width, height, CARD);
        if (selected) {
            rounded(graphics, x, y, width, height, CARD_SELECTED);
            indicator(graphics, x, y, height);
        } else if (hovered) {
            rounded(graphics, x, y, width, height, hover(0x16));
        }
    }

    /** The 2px accent bar marking a selected row, inset from the row's ends when there is room. */
    private static void indicator(GuiGraphics graphics, int x, int y, int height) {
        int inset = height >= 10 ? 3 : height >= 6 ? 1 : 0;
        graphics.fill(x, y + inset, x + 2, y + height - inset, TEXT_ACCENT);
    }

    /** A selected list row: accent tint plus the edge bar. */
    public static void selectedRow(GuiGraphics graphics, int x, int y, int width, int height) {
        rounded(graphics, x, y, width, height, accent(0x26));
        indicator(graphics, x, y, height);
    }

    /** A hovered list row. */
    public static void hoverRow(GuiGraphics graphics, int x, int y, int width, int height) {
        rounded(graphics, x, y, width, height, hover(0x16));
    }

    public enum Button { PRIMARY, NORMAL, DANGER, QUIET }

    /** Button body; pair with {@link #buttonText} for the label colour. */
    public static void button(GuiGraphics graphics, int x, int y, int width, int height,
                              Button kind, boolean hovered, boolean pressed, boolean enabled) {
        if (!enabled) {
            box(graphics, x, y, width, height, kind == Button.QUIET ? 0 : shade(0x14), LINE);
            return;
        }
        switch (kind) {
            case PRIMARY -> box(graphics, x, y, width, height,
                    pressed ? ACCENT_DEEP : hovered ? PRIMARY_HOVER : PRIMARY, PRIMARY_BORDER);
            case DANGER -> box(graphics, x, y, width, height,
                    pressed ? danger(0x55) : hovered ? DANGER_FILL : 0, hovered ? DANGER : danger(0x99));
            case QUIET -> rounded(graphics, x, y, width, height, pressed ? hover(0x26) : hovered ? hover(0x16) : 0);
            case NORMAL -> box(graphics, x, y, width, height,
                    pressed ? SURFACE : hovered ? SURFACE_HIGH : SURFACE, hovered ? LINE_HOVER : LINE_STRONG);
        }
    }

    public static int buttonText(Button kind, boolean hovered, boolean enabled) {
        if (!enabled) return TEXT_DISABLED;
        return switch (kind) {
            case PRIMARY -> PRIMARY_TEXT;
            case DANGER -> DANGER;
            case QUIET, NORMAL -> hovered ? TEXT : TEXT_DIM;
        };
    }

    /** Small square icon button (back arrow, edit pencil, add, close); {@code active} marks a toggled state. */
    public static void iconButton(GuiGraphics graphics, int x, int y, int width, int height,
                                  boolean hovered, boolean active) {
        if (active) box(graphics, x, y, width, height, accent(0x33), TEXT_ACCENT);
        else box(graphics, x, y, width, height, hovered ? SURFACE_HIGH : SURFACE, hovered ? LINE_HOVER : LINE_STRONG);
    }

    /** A filter chip or segment: tinted and outlined in {@code colour} when on. */
    public static void chip(GuiGraphics graphics, int x, int y, int width, int height,
                            boolean on, boolean hovered, int colour) {
        if (on) box(graphics, x, y, width, height, withAlpha(colour, 0x2A), colour);
        else if (hovered) box(graphics, x, y, width, height, hover(0x14), LINE_HOVER);
        else outline(graphics, x, y, width, height, LINE_STRONG);
    }

    /** Small tag: a translucent fill and outline in {@code colour}. */
    public static void tag(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        box(graphics, x, y, width, height, withAlpha(colour, 0x26), withAlpha(colour, 0x8C));
    }

    /** Pill switch with a square knob; the track fills with the accent when on. */
    public static void toggle(GuiGraphics graphics, int x, int y, int width, int height,
                              boolean on, boolean hovered) {
        if (on) box(graphics, x, y, width, height, TEXT_ACCENT, TEXT_ACCENT);
        else box(graphics, x, y, width, height, INSET, hovered ? LINE_HOVER : LINE_STRONG);
        int knob = Math.max(2, height - 2);
        int kx = on ? x + width - knob - 1 : x + 1;
        rounded(graphics, kx, y + 1, knob, knob, on ? TEXT_ON_ACCENT : hovered ? TEXT_DIM : TEXT_FAINT);
    }

    /** Scroll thumb on a faint track; geometry stays the caller's, so hit testing is unchanged. */
    public static void scrollbar(GuiGraphics graphics, int x, int y, int width, int height,
                                 int thumbY, int thumbHeight, boolean active) {
        rounded(graphics, x, y, width, height, shade(0x30));
        rounded(graphics, x, thumbY, width, thumbHeight, active ? TEXT_DIM : TEXT_FAINT);
    }

    /**
     * A progress bar with rounded ends.
     *
     * @param fraction clamped to 0..1; a zero-width fill is skipped so an empty
     *                 bar never shows a stray pixel
     */
    public static void bar(GuiGraphics graphics, int x, int y, int width, int height,
                           float fraction, boolean complete) {
        bar(graphics, x, y, width, height, fraction, complete ? BAR_MASTERED_START : BAR_FILL_START,
                complete ? BAR_MASTERED_END : BAR_FILL_END);
    }

    /** A progress bar in explicit colours (top and bottom of the fill). */
    public static void bar(GuiGraphics graphics, int x, int y, int width, int height,
                           float fraction, int top, int bottom) {
        if (width <= 0 || height <= 0) return;
        rounded(graphics, x, y, width, height, BAR_TRACK);
        int filled = Math.round(Math.max(0.0F, Math.min(1.0F, fraction)) * width);
        if (filled <= 0) return;
        if (height < 3 || filled < 3) {
            graphics.fillGradient(x, y, x + filled, y + height, top, bottom);
            return;
        }
        graphics.fill(x + 1, y, x + filled - 1, y + 1, top);
        graphics.fillGradient(x, y + 1, x + filled, y + height - 1, top, bottom);
        graphics.fill(x + 1, y + height - 1, x + filled - 1, y + height, bottom);
    }

    /** A thin bar whose fill fades left to right from {@code from} to {@code to}, with rounded ends. */
    public static void gradientBar(GuiGraphics graphics, int x, int y, int width, int height,
                                   float fraction, int from, int to) {
        if (width <= 0 || height <= 0) return;
        rounded(graphics, x, y, width, height, BAR_TRACK);
        int fill = Math.round(Math.max(0F, Math.min(1F, fraction)) * width);
        for (int i = 0; i < fill; i++) {
            int colour = fill <= 1 ? from : mix(from, to, (float) i / (fill - 1));
            int cut = height >= 3 && (i == 0 || i == fill - 1) ? 1 : 0;
            graphics.fill(x + i, y + cut, x + i + 1, y + height - cut, colour);
        }
    }

    /**
     * Mastery shown as filled and empty pips.
     *
     * <p>Drawn as shapes <em>and</em> accompanied by the rank name elsewhere, so
     * rank is never communicated by colour alone.</p>
     */
    public static void pips(GuiGraphics graphics, int x, int y, int filled, int total) {
        for (int i = 0; i < total; i++) {
            int px = x + i * 6;
            if (i < filled) rounded(graphics, px, y, 4, 4, TEXT_ACCENT);
            else outline(graphics, px, y, 4, 4, TEXT_FAINT);
        }
    }

    /**
     * A miniature journal drawn in {@code p}'s colours, for the preset picker: frame, sidebar
     * with an active tab, a title, two text lines, a progress bar and a button.
     */
    public static void preview(GuiGraphics graphics, Palette p, int x, int y, int width, int height) {
        graphics.fillGradient(x + 1, y + 1, x + width - 1, y + height - 1, p.panelTop | 0xFF000000, p.panelBottom | 0xFF000000);
        outline(graphics, x, y, width, height, p.panelBorder);
        int side = Math.max(14, width / 4);
        graphics.fillGradient(x + 1, y + 7, x + side, y + height - 1, p.sidebarTop | 0xFF000000, p.sidebarBottom | 0xFF000000);
        graphics.fill(x + side, y + 7, x + side + 1, y + height - 1, p.line);
        graphics.fill(x + 1, y + 6, x + width - 1, y + 7, p.line);
        graphics.fill(x + 4, y + 3, x + 4 + Math.min(18, width / 3), y + 4, p.accent);
        for (int i = 0; i < 3; i++) {
            int ty = y + 10 + i * 6;
            if (ty + 4 > y + height - 2) break;
            if (i == 0) {
                rounded(graphics, x + 2, ty, side - 4, 4, withAlpha(p.accent, 0x40));
                graphics.fill(x + 2, ty, x + 3, ty + 4, p.accent);
            }
            graphics.fill(x + 5, ty + 1, x + side - 4, ty + 2, i == 0 ? p.accent : p.textFaint);
        }
        int cx = x + side + 5, cw = x + width - 5 - cx;
        if (cw < 8) return;
        graphics.fill(cx, y + 11, cx + cw * 3 / 5, y + 12, p.text);
        graphics.fill(cx, y + 15, cx + cw * 4 / 5, y + 16, p.textDim);
        graphics.fill(cx, y + 19, cx + cw / 2, y + 20, p.textFaint);
        int by = y + 23;
        if (by + 3 < y + height - 9) {
            rounded(graphics, cx, by, cw, 3, p.barTrack);
            graphics.fill(cx, by, cx + cw * 3 / 5, by + 3, p.accent);
            graphics.fill(cx + cw * 3 / 5 + 2, by + 1, cx + cw * 3 / 5 + 3, by + 2, p.good);
        }
        int bw = Math.min(cw, 22), bx = x + width - 5 - bw, bh = 6, byy = y + height - bh - 3;
        if (byy > by + 4 && bw >= 10) {
            box(graphics, bx, byy, bw, bh, p.primary, p.primaryBorder);
            graphics.fill(bx + 4, byy + 2, bx + bw - 4, byy + 3, p.primaryText);
            int sw = Math.min(bw, bx - cx - 3);
            if (sw >= 6) box(graphics, cx, byy, sw, bh, p.surface, p.lineStrong);
        }
    }

    // ------------------------------------------------------------------ text

    public static void label(GuiGraphics graphics, Font font, Component text, int x, int y,
                             int colour) {
        graphics.drawString(font, text, x, y, colour, false);
    }

    /** Right-aligned text, used for every number in a label/value row. */
    public static void value(GuiGraphics graphics, Font font, Component text, int right, int y,
                             int colour) {
        graphics.drawString(font, text, right - font.width(text), y, colour, false);
    }

    /** A label on the left and its value on the right of the same row. */
    public static void row(GuiGraphics graphics, Font font, Component label, Component value,
                           int x, int right, int y) {
        label(graphics, font, label, x, y, TEXT_DIM);
        value(graphics, font, value, right, y, TEXT);
    }
}
