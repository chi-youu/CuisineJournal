package com.chi__you.cuisinejournal.data;

import com.chi__you.cuisinejournal.CuisineJournalLog;
import java.util.List;
import java.util.function.Consumer;

public final class CatalogueObservers {
    private CatalogueObservers() {}

    public static void run(String stage, Runnable observer) {
        try { observer.run(); }
        catch (RuntimeException | LinkageError failure) {
            CuisineJournalLog.LOGGER.error("Catalogue observer failed: {}", stage, failure);
        }
    }

    public static <T> void forEach(String stage, List<T> recipients, Consumer<T> observer) {
        for (T recipient : List.copyOf(recipients)) accept(stage, recipient, observer);
    }

    public static <T> void accept(String stage, T recipient, Consumer<T> observer) {
        try { observer.accept(recipient); }
        catch (RuntimeException | LinkageError failure) {
            CuisineJournalLog.LOGGER.error("Catalogue observer failed: {} for {}", stage, recipient, failure);
        }
    }
}
