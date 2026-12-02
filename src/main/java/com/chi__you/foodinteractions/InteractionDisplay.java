package com.chi__you.foodinteractions;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** One existing interaction, represented as display data only. */
public record InteractionDisplay(ResourceLocation block, ResourceLocation source,
                                 JsonElement input, ResourceLocation output, int count,
                                 Map<String, String> state, String kind, String evidence,
                                 String statusHint) {
    public static final String NAMESPACE = "food_interaction_recipes";
    public static final ResourceLocation RECIPE_TYPE_ID = ResourceLocation.fromNamespaceAndPath(NAMESPACE, "block_interaction");
    public static final String STATUS_OPEN_LID = "open_lid";
    public static final String STATUS_MATURE = "mature";
    public static final String STATUS_SERVINGS_PREFIX = "servings:";

    public enum ActionType {
        SERVING("serving", "food_interaction_recipes.jei.action.serving", "textures/jei/action_serving.png"),
        CUTTING("cutting", "food_interaction_recipes.jei.action.cutting", "textures/jei/action_cutting.png"),
        EMPTY_HAND("empty_hand", "food_interaction_recipes.jei.action.empty_hand", "textures/jei/action_empty_hand.png"),
        FREEZING("freezing", "food_interaction_recipes.jei.action.freezing", "textures/jei/action_wait.png");

        private final String id;
        private final String translationKey;
        private final ResourceLocation texture;

        ActionType(String id, String translationKey, String texturePath) {
            this.id = id;
            this.translationKey = translationKey;
            this.texture = ResourceLocation.fromNamespaceAndPath(NAMESPACE, texturePath);
        }

        public String id() { return id; }
        public String translationKey() { return translationKey; }
        public ResourceLocation texture() { return texture; }

        public static ActionType classify(String kind, boolean emptyHand) {
            if ("freezing".equals(kind)) return FREEZING;
            if (emptyHand) return EMPTY_HAND;
            if ("cutting".equals(kind)) return CUTTING;
            return SERVING;
        }
    }

    public InteractionDisplay(ResourceLocation block, ResourceLocation source,
                              JsonElement input, ResourceLocation output, int count,
                              Map<String, String> state, String kind, String evidence) {
        this(block, source, input, output, count, state, kind, evidence, deriveStatusHint(block, state, kind));
    }

    public InteractionDisplay {
        state = state == null ? Map.of() : Map.copyOf(state);
        kind = kind == null || kind.isEmpty() ? "serving" : kind;
        evidence = evidence == null ? "" : evidence;
        statusHint = statusHint == null ? "" : statusHint;
    }

    public InteractionDisplay withStatusHint(String nextHint) {
        return new InteractionDisplay(block, source, input, output, count, state, kind, evidence, nextHint);
    }

    public static String deriveStatusHint(ResourceLocation block, Map<String, String> state, String kind) {
        if (state == null || state.isEmpty()) return "";
        if (!"freezing".equals(kind)) {
            if ("false".equals(state.get("covered")) || "true".equals(state.get("open"))) {
                return STATUS_OPEN_LID;
            }
        }
        if (block != null && block.getPath().contains("cheese_mold") && "5".equals(state.get("level"))) {
            return STATUS_MATURE;
        }
        return "";
    }

    public static boolean isEmptyHandInput(JsonElement element) {
        if (element == null || element.isJsonNull()) return true;
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("type") && "lychee:always_true".equals(obj.get("type").getAsString())) return true;
            if (obj.has("item") && "minecraft:air".equals(obj.get("item").getAsString())) return true;
            return obj.size() == 0;
        }
        return element.isJsonArray() && element.getAsJsonArray().isEmpty();
    }

    public boolean emptyHand() {
        return isEmptyHandInput(input);
    }

    public ActionType actionType() {
        return ActionType.classify(kind, emptyHand());
    }

    public ResourceLocation recipeId() {
        String suffix = state.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "_" + entry.getValue())
                .collect(java.util.stream.Collectors.joining("_"));
        return ResourceLocation.fromNamespaceAndPath(NAMESPACE,
                kind + "/" + block.getNamespace() + "/" + block.getPath() + "/"
                        + output.getNamespace() + "/" + output.getPath() + (suffix.isEmpty() ? "" : "/" + suffix));
    }

    public JsonObject json() {
        JsonObject json = new JsonObject();
        json.addProperty("type", RECIPE_TYPE_ID.toString());
        json.addProperty("block", block.toString());
        if (source != null) json.addProperty("source", source.toString());
        boolean empty = emptyHand();
        json.addProperty("empty_hand", empty);
        if (!empty && input != null) json.add("input", input.deepCopy());
        json.addProperty("output", output.toString());
        json.addProperty("count", Math.max(1, count));
        if (!state.isEmpty()) {
            JsonObject properties = new JsonObject();
            state.forEach(properties::addProperty);
            json.add("state", properties);
        }
        json.addProperty("kind", kind);
        if (!statusHint.isEmpty()) json.addProperty("status_hint", statusHint);
        if (!evidence.isEmpty()) json.addProperty("evidence", evidence);
        return json;
    }
}
