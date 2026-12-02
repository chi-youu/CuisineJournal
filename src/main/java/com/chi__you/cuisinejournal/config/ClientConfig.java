package com.chi__you.cuisinejournal.config;


import java.util.ArrayList;
import java.util.List;

/**
 * Client-only preferences.
 *
 * <p>Nothing here can influence progression. The client asks the server for
 * data and decides how to draw it; that is the whole extent of its authority
 *.</p>
 */
public final class ClientConfig {

    /** Where the compact stats panel beside a container screen appears. */
    public enum SidePanel {
        /** Beside cooking workstations. */
        CULINARY,
        OFF
    }


    /** Journal colour presets, in the settings' display order; the first is the default, the last uses {@link CustomTheme}. */
    public static final String THEME_CLASSIC = "classic", THEME_EMBER = "ember", THEME_MIDNIGHT = "midnight",
            THEME_MATCHA = "matcha", THEME_BERRY = "berry", THEME_PARCHMENT = "parchment", THEME_CUSTOM = "custom";
    public static final List<String> THEMES = List.of(THEME_CLASSIC, THEME_EMBER, THEME_MIDNIGHT, THEME_MATCHA,
            THEME_BERRY, THEME_PARCHMENT, THEME_CUSTOM);

    public Journal journal = new Journal();
    public Appearance appearance = new Appearance();
    public FoodHud foodHud = new FoodHud();
    public CookingHud cookingHud = new CookingHud();
    public RecipeHud recipeHud = new RecipeHud();
    public SidePanelHud sidePanelHud = new SidePanelHud();
    public Notifications notifications = new Notifications();
    public Tooltips tooltips = new Tooltips();

    public static final class Tooltips {
        @Comment("Hold Shift to show cooking history and bonus details in food tooltips.")
        public boolean requireModifier = true;
    }

    @Comment("The journal screen, opened with the keybind (J by default).")
    public static final class Journal {
        @Comment("Initial page: overview, ingredients, collections, challenges or statistics.")
        public String defaultPage = "overview";
        @Comment("Lines of recent activity on the overview. Range 0 - 32.")
        public int recentActivityLines = 6;
        @Comment("Dish journal home page shows every food in one grid instead of category cards.")
        public boolean allFoodsView = false;
        @Comment("CULINARY shows the side panel at cooking workstations. OFF hides it.")
        public SidePanel sidePanel = SidePanel.CULINARY;
    }

    @Comment("Colours of the journal, its settings, HUD panels and the workstation side panel.")
    public static final class Appearance {
        @Comment("Colour preset: classic, ember, midnight, matcha, berry, parchment or custom.")
        public String theme = THEME_CLASSIC;
        public CustomTheme custom = new CustomTheme();
        @Comment("Colour sets saved from the custom editor: a name and the eight colours in editing order. Up to 24.")
        public List<SavedTheme> saved = new ArrayList<>();
    }

    /** One saved custom colour set. */
    public static final class SavedTheme {
        public static final int LIMIT = 24, NAME_LENGTH = 16;
        public String name = "";
        public List<String> colours = new ArrayList<>();

        public SavedTheme() { }

        public SavedTheme(String name, int[] rgb) {
            this.name = name;
            colours(rgb);
        }

        /** The colours as RGB; a missing or broken entry reads as that slot's default. */
        public int[] rgb() {
            int[] rgb = new int[CustomTheme.SLOTS];
            for (int slot = 0; slot < rgb.length; slot++)
                rgb[slot] = parseColour(colours != null && slot < colours.size() ? colours.get(slot) : null, CustomTheme.DEFAULTS[slot]);
            return rgb;
        }

        public void colours(int[] rgb) {
            colours = new ArrayList<>();
            for (int value : rgb) colours.add(formatColour(value));
        }
    }

    @Comment({"The custom preset's colours as #RRGGBB, edited in Settings > Appearance > Custom.",
            "Every other tone is derived from these; a light background gives light panels."})
    public static final class CustomTheme {
        /** Slots in editing order, as {@link #get} and {@link #set} index them. */
        public static final int ACCENT = 0, SECONDARY = 1, BACKGROUND = 2, TEXT = 3, GOOD = 4, DANGER = 5,
                ADJUSTED = 6, PERFECT = 7, SLOTS = 8;
        /** Classic's colours: a fresh custom preset starts as the default one. */
        static final int[] DEFAULTS = {0xE8A93C, 0xD9C4A0, 0x201811, 0xF3E6D0, 0x8FBF5E, 0xD9634C, 0x7FA7C9, 0xD08CFF};

        @Comment("Titles, buttons, selection and progress bars.")
        public String accent = "#E8A93C";
        @Comment("Item and material names.")
        public String secondary = "#D9C4A0";
        @Comment("Panel background.")
        public String background = "#201811";
        @Comment("Body text; dimmer text is blended towards the background.")
        public String text = "#F3E6D0";
        @Comment("Completed and satisfied states.")
        public String good = "#8FBF5E";
        @Comment("Warnings and removal.")
        public String danger = "#D9634C";
        @Comment("Values changed from their defaults.")
        public String adjusted = "#7FA7C9";
        @Comment("Perfect quality.")
        public String perfect = "#D08CFF";
        /** Counts {@link #set} calls, so the theme notices edits without re-reading the strings each frame. */
        private transient int revision;

        public int revision() { return revision; }

        /** The colour in {@code slot} as RGB; a value that is not a colour reads as the default. */
        public int get(int slot) {
            String value = switch (slot) {
                case ACCENT -> accent;
                case SECONDARY -> secondary;
                case BACKGROUND -> background;
                case TEXT -> text;
                case GOOD -> good;
                case DANGER -> danger;
                case ADJUSTED -> adjusted;
                default -> perfect;
            };
            return parseColour(value, DEFAULTS[Math.max(0, Math.min(SLOTS - 1, slot))]);
        }

        public void set(int slot, int rgb) {
            String value = formatColour(rgb);
            switch (slot) {
                case ACCENT -> accent = value;
                case SECONDARY -> secondary = value;
                case BACKGROUND -> background = value;
                case TEXT -> text = value;
                case GOOD -> good = value;
                case DANGER -> danger = value;
                case ADJUSTED -> adjusted = value;
                default -> perfect = value;
            }
            revision++;
        }

        /** All eight colours as RGB, in slot order. */
        public int[] rgb() {
            int[] rgb = new int[SLOTS];
            for (int slot = 0; slot < SLOTS; slot++) rgb[slot] = get(slot);
            return rgb;
        }

        void normalise() {
            for (int slot = 0; slot < SLOTS; slot++) set(slot, get(slot));
        }
    }

    @Comment("Food slot HUD appearance. Independent of the cooking experience bar.")
    public static final class FoodHud {
        @Comment("Use the larger SOL-style food slot icons.")
        public boolean useLargeFoodIcons = true;
        @Comment("Show the current health regeneration per second right of the hotbar.")
        public boolean showRegenRate = true;
    }

    @Comment("Optional cooking level and experience bar, not vanilla enchanting XP. Off by default.")
    public static final class CookingHud {
        @Comment("Off by default: the HUD must not be permanently cluttered.")
        public boolean enabled = false;
        @Comment("Show the bar only briefly after XP is gained.")
        public boolean onlyWhileActive = true;
        @Comment("How long it stays up, in ticks. Range 20 - 1200.")
        public int visibleTicks = 60;
        @Comment("TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT or BOTTOM_RIGHT.")
        public Anchor anchor = Anchor.TOP_LEFT;
        @Comment("Scaled HUD units from that corner. Range -8192 - 8192.")
        public int offsetX = 4;
        public int offsetY = 4;
        @Comment("Range 0.5 - 3.0.")
        public float scale = 1.0F;

        public enum Anchor {
            TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
        }
    }

    @Comment("Recipe tracker layout, independent of the cooking XP bar.")
    public static final class RecipeHud {
        public CookingHud.Anchor anchor = CookingHud.Anchor.TOP_LEFT;
        @Comment("Offset in scaled HUD units from the selected corner. Range 0 - 8192.")
        public int offsetX = 4;
        public int offsetY = 4;
        @Comment("Tracker scale. Range 0.5 - 3.0.")
        public float scale = 1F;
        public boolean showDishIcons = true;
        public boolean showToolIcons = false;
        public boolean showIngredientIcons = true;
        @Comment("Subrecipe rows draw smaller text and icons than the dish and its direct materials (HUD and tracking list).")
        public boolean levelSizes = true;
        @Comment("Text size of the dish and its direct materials, in percent. Range 50 - 150.")
        public int mainTextSize = 100;
        @Comment({"Text size of subrecipe rows while levelSizes is on, in percent. Range 50 - 150.",
                "Drawn at two screen pixels per font pixel at least, so CJK glyphs keep every stroke."})
        public int nestedTextSize = 80;
    }

    @Comment("Workstation side panel. Anchors and offsets are relative to the current container, independent of other HUDs.")
    public static final class SidePanelHud {
        @Comment("TOP_LEFT/BOTTOM_LEFT dock outside the container's left; RIGHT docks outside its right.")
        public CookingHud.Anchor anchor = CookingHud.Anchor.TOP_RIGHT;
        @Comment("Gap from the container in panel units; negative values allow moving over the container.")
        public int offsetX = 6;
        public int offsetY = 0;
        public float scale = 1F;
    }

    @Comment("Toasts and popups. Each type is individually suppressible.")
    public static final class Notifications {
        public boolean discoveries = true;
        public boolean masteryRanks = true;
        public boolean levelUps = true;
        public boolean challenges = true;
        public boolean milestones = true;
        public boolean xpPopups = true;
        @Comment("Rapid gains are summed into one popup rather than spamming.")
        public int xpPopupAggregationTicks = 30;
        @Comment("Play progression notification sounds. Does not control journal button sounds.")
        public boolean playSounds = true;
        @Comment("Toasts per second before further ones are dropped.")
        public int maxToastsPerSecond = 2;
    }

    public List<String> validate() {
        List<String> issues = new ArrayList<>();
        if (tooltips == null) tooltips = new Tooltips();

        if (recipeHud == null) recipeHud = new RecipeHud();
        if (sidePanelHud == null) sidePanelHud = new SidePanelHud();
        if (sidePanelHud.anchor == null) sidePanelHud.anchor = CookingHud.Anchor.TOP_RIGHT;
        sidePanelHud.offsetX = clamp(sidePanelHud.offsetX, -8192, 8192, "sidePanelHud.offsetX", issues);
        sidePanelHud.offsetY = clamp(sidePanelHud.offsetY, -8192, 8192, "sidePanelHud.offsetY", issues);
        sidePanelHud.scale = clamp(sidePanelHud.scale, .5F, 3F, "sidePanelHud.scale", issues);
        if (recipeHud.anchor == null) recipeHud.anchor = CookingHud.Anchor.TOP_LEFT;
        recipeHud.offsetX = clamp(recipeHud.offsetX, 0, 8192, "recipeHud.offsetX", issues);
        recipeHud.offsetY = clamp(recipeHud.offsetY, 0, 8192, "recipeHud.offsetY", issues);
        recipeHud.scale = clamp(recipeHud.scale, .5F, 3F, "recipeHud.scale", issues);
        recipeHud.mainTextSize = clamp(recipeHud.mainTextSize, 50, 150, "recipeHud.mainTextSize", issues);
        recipeHud.nestedTextSize = clamp(recipeHud.nestedTextSize, 50, 150, "recipeHud.nestedTextSize", issues);

        if (journal.sidePanel == null) journal.sidePanel = SidePanel.CULINARY;
        if (cookingHud.anchor == null) cookingHud.anchor = CookingHud.Anchor.TOP_LEFT;
        if (appearance == null) appearance = new Appearance();
        appearance.theme = normaliseTheme(appearance.theme);
        if (appearance.custom == null) appearance.custom = new CustomTheme();
        appearance.custom.normalise();
        if (appearance.saved == null) appearance.saved = new ArrayList<>();
        appearance.saved.removeIf(entry -> entry == null || entry.name == null || entry.name.isBlank());
        for (SavedTheme entry : appearance.saved) {
            entry.name = shorten(entry.name.strip(), SavedTheme.NAME_LENGTH);
            entry.colours(entry.rgb());
        }
        while (appearance.saved.size() > SavedTheme.LIMIT) appearance.saved.remove(appearance.saved.size() - 1);
        journal.defaultPage = normalisePage(journal.defaultPage);
        journal.recentActivityLines = clamp(journal.recentActivityLines, 0, 32,
                "journal.recentActivityLines", issues);

        cookingHud.visibleTicks = clamp(cookingHud.visibleTicks, 20, 1200, "cookingHud.visibleTicks", issues);
        cookingHud.offsetX = clamp(cookingHud.offsetX, -8192, 8192, "cookingHud.offsetX", issues);
        cookingHud.offsetY = clamp(cookingHud.offsetY, -8192, 8192, "cookingHud.offsetY", issues);
        cookingHud.scale = clamp(cookingHud.scale, 0.5F, 3.0F, "cookingHud.scale", issues);


        notifications.xpPopupAggregationTicks = clamp(notifications.xpPopupAggregationTicks, 1, 200,
                "notifications.xpPopupAggregationTicks", issues);
        notifications.maxToastsPerSecond = clamp(notifications.maxToastsPerSecond, 1, 20,
                "notifications.maxToastsPerSecond", issues);


        return issues;
    }

    public static String normalisePage(String id) {
        if (id == null) return "overview";
        return switch (id) {
            case "recipes" -> "collections";
            case "methods", "records" -> "statistics";
            case "overview", "ingredients", "collections", "challenges", "statistics" -> id;
            default -> "overview";
        };
    }

    /** An unknown preset (typo, removed preset) falls back to the default rather than failing the file. */
    public static String normaliseTheme(String id) {
        if (id == null) return THEME_CLASSIC;
        String value = id.strip().toLowerCase(java.util.Locale.ROOT);
        return THEMES.contains(value) ? value : THEME_CLASSIC;
    }

    /** {@code #RRGGBB} as RGB; the # is optional and case does not matter. Anything else gives {@code fallback}. */
    public static int parseColour(String value, int fallback) {
        if (value == null) return fallback;
        String hex = value.strip();
        if (hex.startsWith("#")) hex = hex.substring(1);
        if (hex.length() != 6 || !hex.chars().allMatch(c -> Character.digit(c, 16) >= 0)) return fallback;
        return Integer.parseInt(hex, 16);
    }

    public static String formatColour(int rgb) {
        return String.format(java.util.Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    /** The first {@code limit} code points, so a name is never cut inside a surrogate pair. */
    public static String shorten(String text, int limit) {
        return text.codePointCount(0, text.length()) <= limit ? text : text.substring(0, text.offsetByCodePoints(0, limit));
    }

    @SuppressWarnings("unchecked")
    static void migrateSections(java.util.Map<String, Object> source) {
        Object legacy = source.remove("hud");
        if (legacy instanceof java.util.Map<?, ?> values) {
            var cooking = (java.util.Map<String, Object>) source.computeIfAbsent("cookingHud",
                    ignored -> new java.util.LinkedHashMap<String, Object>());
            var food = (java.util.Map<String, Object>) source.computeIfAbsent("foodHud",
                    ignored -> new java.util.LinkedHashMap<String, Object>());
            values.forEach((key, value) -> {
                if ("useLargeFoodIcons".equals(key) || "showRegenRate".equals(key)) food.putIfAbsent(key.toString(), value);
                else cooking.putIfAbsent(key.toString(), value);
            });
        }
        if (source.get("journal") instanceof java.util.Map<?, ?> journal
                && "ALWAYS".equalsIgnoreCase(String.valueOf(journal.get("sidePanel")))) {
            ((java.util.Map<String, Object>) journal).put("sidePanel", "CULINARY");
        }

        // Older versions drew the tracker and level bar as a single panel at the cooking HUD anchor.
        if (!source.containsKey("recipeHud") && source.get("cookingHud") instanceof java.util.Map<?, ?> cooking) {
            var tracking = new java.util.LinkedHashMap<String, Object>();
            tracking.put("anchor", cooking.get("anchor") == null ? "TOP_LEFT" : cooking.get("anchor"));
            for (String key : List.of("offsetX", "scale")) {
                if (cooking.containsKey(key)) tracking.put(key, cooking.get(key));
            }
            int inset = cooking.get("offsetY") instanceof Number offset ? offset.intValue() : 4;
            tracking.put("offsetY", Math.min(8192L, Math.max(0L, (long) inset) + 22));
            source.put("recipeHud", tracking);
        }
    }

    private static int clamp(int value, int min, int max, String field, List<String> issues) {
        int clamped = Math.max(min, Math.min(max, value));
        if (clamped != value) {
            issues.add(field + " was " + value + "; clamped to " + clamped);
        }
        return clamped;
    }

    private static float clamp(float value, float min, float max, String field,
                               List<String> issues) {
        if (Float.isNaN(value)) {
            issues.add(field + " was not a number; reset to " + min);
            return min;
        }
        float clamped = Math.max(min, Math.min(max, value));
        if (clamped != value) {
            issues.add(field + " was " + value + "; clamped to " + clamped);
        }
        return clamped;
    }
}
