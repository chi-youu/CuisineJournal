package com.chi__you.cuisinejournal.client.journal;

import net.minecraft.network.chat.Component;
import java.util.Comparator;

/** Sort selection belongs to each food grid, not to the shared dropdown widget. */
public final class DishSort {
    public enum Key {
        PREPARED("most_cooked"), CREATIVE("creative"), NUTRITION("food_points"), EATING_TIME("eating_time"), CATEGORY("category");
        final String translation;
        Key(String suffix) { translation = "cuisinejournal.sort." + suffix; }
        boolean directional() { return this == NUTRITION || this == EATING_TIME; }
    }

    private Key key = Key.PREPARED;
    private boolean ascending;

    public Key key() { return key; }

    public void select(Key selected) {
        ascending = selected.directional() && selected == key && !ascending;
        key = selected;
    }

    public Component label(Key option) {
        var text = Component.translatable(option.translation);
        return option == key && option.directional() ? text.append(ascending ? " ↑" : " ↓") : text;
    }

    public <T> Comparator<T> numericOrder(java.util.function.Predicate<T> available,
                                         Comparator<T> values, Comparator<T> creative) {
        var primary = ascending ? values : values.reversed();
        return (left, right) -> {
            boolean leftAvailable = available.test(left), rightAvailable = available.test(right);
            if (leftAvailable != rightAvailable) return leftAvailable ? -1 : 1;
            int order = leftAvailable ? primary.compare(left, right) : 0;
            return order != 0 ? order : creative.compare(left, right);
        };
    }
}
