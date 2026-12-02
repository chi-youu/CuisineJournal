package com.chi__you.foodinteractions;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Display-only recipe representing an existing host block interaction. Never matches or crafts. */
public final class FoodInteractionRecipe implements Recipe<Container> {
    private final ResourceLocation id;
    private final ResourceLocation block;
    private final ResourceLocation source;
    private final Ingredient handInput;
    private final boolean emptyHand;
    private final ResourceLocation output;
    private final int count;
    private final Map<String, String> state;
    private final String kind;
    private final String statusHint;

    public FoodInteractionRecipe(ResourceLocation id, ResourceLocation block, ResourceLocation source,
                                 Ingredient handInput, boolean emptyHand, ResourceLocation output, int count,
                                 Map<String, String> state, String kind, String statusHint) {
        this.id = id;
        this.block = block;
        this.source = source;
        this.handInput = emptyHand || handInput == null ? Ingredient.EMPTY : handInput;
        this.emptyHand = emptyHand || this.handInput.isEmpty();
        this.output = output;
        this.count = Math.max(1, count);
        this.state = state == null ? Map.of() : Map.copyOf(state);
        this.kind = kind == null || kind.isEmpty() ? "serving" : kind;
        this.statusHint = statusHint == null ? "" : statusHint;
    }

    public static FoodInteractionRecipe fromDisplay(InteractionDisplay display) {
        boolean empty = display.emptyHand();
        Ingredient ingredient = empty ? Ingredient.EMPTY : parseIngredient(display.input());
        return new FoodInteractionRecipe(
                display.recipeId(), display.block(), display.source(),
                ingredient, empty || ingredient.isEmpty(),
                display.output(), display.count(), display.state(),
                display.kind(), display.statusHint());
    }

    public static Ingredient parseIngredient(JsonElement element) {
        if (InteractionDisplay.isEmptyHandInput(element)) return Ingredient.EMPTY;
        List<Ingredient.Value> values = new ArrayList<>();
        collectValues(element, values);
        return values.isEmpty() ? Ingredient.EMPTY : Ingredient.fromValues(values.stream());
    }

    private static void collectValues(JsonElement element, List<Ingredient.Value> values) {
        if (element == null || element.isJsonNull()) return;
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (JsonElement child : array) collectValues(child, values);
            return;
        }
        if (!element.isJsonObject()) return;
        JsonObject obj = element.getAsJsonObject();
        if (obj.has("tag")) {
            ResourceLocation tagId = ResourceLocation.parse(obj.get("tag").getAsString());
            values.add(new Ingredient.TagValue(TagKey.create(Registries.ITEM, tagId)));
        } else if (obj.has("item")) {
            ResourceLocation itemId = ResourceLocation.parse(obj.get("item").getAsString());
            if (!"minecraft:air".equals(itemId.toString()) && BuiltInRegistries.ITEM.containsKey(itemId)) {
                Item item = BuiltInRegistries.ITEM.get(itemId);
                if (item != Items.AIR) values.add(new Ingredient.ItemValue(new ItemStack(item)));
            }
        }
    }

    public ResourceLocation block() { return block; }
    public ResourceLocation source() { return source; }
    public Ingredient handInput() { return handInput; }
    public boolean emptyHand() { return emptyHand; }
    public ResourceLocation output() { return output; }
    public int count() { return count; }
    public Map<String, String> state() { return state; }
    public String kind() { return kind; }
    public String statusHint() { return statusHint; }

    public InteractionDisplay.ActionType actionType() {
        return InteractionDisplay.ActionType.classify(kind, emptyHand);
    }

    public Block resolvedBlock() {
        return InteractionBlockDisplay.resolveBlock(block);
    }

    public BlockState resolvedBlockState() {
        return InteractionBlockDisplay.resolveBlockState(block, state);
    }

    public Item resolvedSourceItem() {
        return InteractionBlockDisplay.sourceItem(source, resolvedBlock());
    }

    public ItemStack outputStack() {
        Item item = BuiltInRegistries.ITEM.containsKey(output) ? BuiltInRegistries.ITEM.get(output) : Items.AIR;
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    /** Stable cross-classloader accessor used by Cuisine Journal's catalogue reader. */
    public ItemStack foodInteractionOutput() { return outputStack(); }

    /** Stable cross-classloader accessor used by Cuisine Journal's catalogue reader. */
    public ResourceLocation foodInteractionSource() {
        if (source != null) return source;
        Item item = resolvedSourceItem();
        return item == Items.AIR ? null : BuiltInRegistries.ITEM.getKey(item);
    }

    @Override public boolean matches(Container container, Level level) { return false; }
    @Override public ItemStack assemble(Container container, RegistryAccess access) { return ItemStack.EMPTY; }
    @Override public boolean canCraftInDimensions(int width, int height) { return false; }
    @Override public ItemStack getResultItem(RegistryAccess access) { return outputStack(); }
    @Override public boolean isSpecial() { return true; }
    @Override public ResourceLocation getId() { return id; }
    @Override public RecipeSerializer<?> getSerializer() { return FoodInteractionRegistry.serializer(); }
    @Override public RecipeType<?> getType() { return FoodInteractionRegistry.type(); }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        if (emptyHand || handInput.isEmpty()) return NonNullList.create();
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(handInput);
        return list;
    }

    public static final class Serializer implements RecipeSerializer<FoodInteractionRecipe> {
        @Override
        public FoodInteractionRecipe fromJson(ResourceLocation id, JsonObject json) {
            ResourceLocation block = ResourceLocation.parse(GsonHelper.getAsString(json, "block"));
            ResourceLocation source = json.has("source") ? ResourceLocation.parse(GsonHelper.getAsString(json, "source")) : null;
            boolean empty = GsonHelper.getAsBoolean(json, "empty_hand", !json.has("input"));
            Ingredient input = empty ? Ingredient.EMPTY : parseIngredient(json.get("input"));
            ResourceLocation output = ResourceLocation.parse(GsonHelper.getAsString(json, "output"));
            int count = GsonHelper.getAsInt(json, "count", 1);
            Map<String, String> state = new LinkedHashMap<>();
            if (json.has("state") && json.get("state").isJsonObject()) {
                for (var entry : json.getAsJsonObject("state").entrySet()) {
                    state.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
            String kind = GsonHelper.getAsString(json, "kind", "serving");
            String statusHint = GsonHelper.getAsString(json, "status_hint", "");
            return new FoodInteractionRecipe(id, block, source, input, empty || input.isEmpty(), output, count, state, kind, statusHint);
        }

        @Override
        public FoodInteractionRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            ResourceLocation block = buf.readResourceLocation();
            ResourceLocation source = buf.readBoolean() ? buf.readResourceLocation() : null;
            boolean empty = buf.readBoolean();
            Ingredient input = empty ? Ingredient.EMPTY : Ingredient.fromNetwork(buf);
            ResourceLocation output = buf.readResourceLocation();
            int count = buf.readVarInt();
            int stateSize = buf.readVarInt();
            Map<String, String> state = new LinkedHashMap<>(stateSize);
            for (int i = 0; i < stateSize; i++) {
                state.put(buf.readUtf(), buf.readUtf());
            }
            String kind = buf.readUtf();
            String statusHint = buf.readUtf();
            return new FoodInteractionRecipe(id, block, source, input, empty, output, count, state, kind, statusHint);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, FoodInteractionRecipe recipe) {
            buf.writeResourceLocation(recipe.block);
            buf.writeBoolean(recipe.source != null);
            if (recipe.source != null) buf.writeResourceLocation(recipe.source);
            buf.writeBoolean(recipe.emptyHand);
            if (!recipe.emptyHand) recipe.handInput.toNetwork(buf);
            buf.writeResourceLocation(recipe.output);
            buf.writeVarInt(recipe.count);
            buf.writeVarInt(recipe.state.size());
            recipe.state.forEach((k, v) -> {
                buf.writeUtf(k);
                buf.writeUtf(v);
            });
            buf.writeUtf(recipe.kind);
            buf.writeUtf(recipe.statusHint);
        }
    }
}
