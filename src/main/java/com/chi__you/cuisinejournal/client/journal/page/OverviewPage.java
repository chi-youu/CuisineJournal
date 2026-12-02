package com.chi__you.cuisinejournal.client.journal.page;

import com.chi__you.cuisinejournal.client.ClientJournalState;
import com.chi__you.cuisinejournal.client.journal.JournalPage;
import com.chi__you.cuisinejournal.client.journal.JournalText;
import com.chi__you.cuisinejournal.client.journal.JournalTheme;
import com.chi__you.cuisinejournal.client.journal.ActivityPresentation;
import com.chi__you.cuisinejournal.client.compat.CuisineUiSoundCompat;
import com.chi__you.cuisinejournal.culinary.ActivityEntry;
import com.chi__you.cuisinejournal.culinary.MealStamp;
import com.chi__you.cuisinejournal.mastery.MasteryRank;
import com.chi__you.cuisinejournal.network.Packets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The landing page: where am I, and what did I do lately.
 *
 * <p>Left column — overall progress: cooking level, dish / ingredient discovery and star
 * collection, each one line with its bar. Right column — challenges, most prepared / eaten
 * (click to open the dish) and recent activity with repeats
 * folded ("made X ×6"). Full totals live on the statistics page.</p>
 */
public final class OverviewPage extends BasePage {

    private static final int COLUMN_GAP = 12;
    private static final int ICON = 12;
    private static final float SMALL = 0.75F;

    private record Hit(int x, int y, int w, int h, ResourceLocation dish, boolean challenges,
                       MealStamp stamp) {
        Hit(int x, int y, int w, int h, ResourceLocation dish, boolean challenges) {
            this(x, y, w, h, dish, challenges, null);
        }

        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Hit> hits = new ArrayList<>();
    private int overviewScroll, overviewContentHeight;
    private final Map<String, Float> grow = new HashMap<>();
    private long lastFrame;
    private float frameStep;
    private int mouseX, mouseY;

    @Override
    public String id() {
        return "overview";
    }

    @Override
    public Component title() {
        return Component.translatable("cuisinejournal.page.overview");
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable("cuisinejournal.overview." + key, args);
    }

    @Override
    public void render(GuiGraphics graphics, int mx, int my, float partialTick) {
        hits.clear();
        mouseX = mx; mouseY = my;
        long now = System.nanoTime();
        frameStep = (lastFrame == 0 ? 0F : Math.min(0.1F, (now - lastFrame) / 1_000_000_000F)) / 0.12F;
        lastFrame = now;
        // Two columns when there is room, one when the window is narrow.
        boolean split = width >= 350;
        int columnWidth = split ? (width - COLUMN_GAP - 4) / 2 : width - 4;
        overviewScroll=Math.max(0,Math.min(overviewScroll,Math.max(0,overviewContentHeight-height)));
        int startY = y - overviewScroll + 4;
        graphics.enableScissor(x-3,y-4,x+width,y+height);
        try {
            int progressBottom=renderProgress(graphics,x,columnWidth,startY);
            int recentBottom=split
                    ?renderRecent(graphics,x+columnWidth+COLUMN_GAP,width-columnWidth-COLUMN_GAP-4,startY)
                    :renderRecent(graphics,x,columnWidth,progressBottom+12);
            overviewContentHeight=Math.max(progressBottom,recentBottom) - startY + 8;
        } finally { graphics.disableScissor(); }
        if(overviewContentHeight>height) {
            int thumb=Math.max(12,height*height/overviewContentHeight);
            int top=y+(height-thumb)*overviewScroll/Math.max(1,overviewContentHeight-height);
            graphics.fill(x+width-2,top,x+width,top+thumb,JournalTheme.TEXT_FAINT);
        }
        if(mx<x||mx>=x+width||my<y||my>=y+height)return;
        for (Hit hit : hits) {
            if (hit.dish() == null || !hit.contains(mx, my)) continue;
            ItemStack stack = JournalText.stackOf(hit.dish());
            // A preparation hit carries the stars and cook it had at the time, so the
            // tooltip reads like the stack that came out of the kitchen that day.
            if (hit.stamp() != null) hit.stamp().write(stack);
            JournalText.renderItemTooltip(graphics, font(), stack,
                    List.of(Component.translatable("cuisinejournal.overview.open_dish")
                            .withStyle(s -> s.withColor(JournalTheme.TEXT_FAINT))), mx, my);
            break;
        }
    }

    // ------------------------------------------------------------ left column

    private int renderProgress(GuiGraphics g, int columnX, int columnWidth, int startY) {
        int right = columnX + columnWidth;
        JournalTheme.ruledHeading(g, font(), tr("profile"), columnX, startY + 11, columnWidth);
        int cursor = startY + 17;

        g.drawString(font(), tr("level_line", Component.literal(String.valueOf(ClientJournalState.cookingLevel()))
                .withStyle(st -> st.withColor(JournalTheme.TEXT_ACCENT))), columnX, cursor, JournalTheme.TEXT, false);
        long into = ClientJournalState.xpIntoLevel(), needed = ClientJournalState.xpForCurrentLevel();
        if (!JournalText.cozy()) {
            Component xp = Component.literal(needed < 0 ? JournalText.number(into) + " XP"
                    : JournalText.number(into) + " / " + JournalText.number(needed));
            JournalTheme.value(g, font(), xp, right, cursor, JournalTheme.TEXT_DIM);
        }
        cursor += 11;
        JournalTheme.bar(g, columnX, cursor, right - columnX, 6, needed <= 0 ? 1F : (float) into / needed, needed < 0);
        cursor += 10;

        int total = ClientJournalState.dishCount(), discovered = ClientJournalState.discoveredCount();
        int ingredients = ClientJournalState.ingredientsDiscovered(), ingredientTotal = ClientJournalState.totalIngredients();
        int[] stars = ClientJournalState.starSummary();
        cursor = row(g, columnX, right, cursor, tr("discovered_dishes"), fraction(discovered, total));
        cursor = row(g, columnX, right, cursor, tr("discovered_ingredients"), fraction(ingredients, ingredientTotal));
        if (stars[1] > 0) cursor = row(g, columnX, right, cursor, tr("stars_earned"), fraction(stars[0], stars[1]));
        cursor = row(g, columnX, right, cursor, tr("prepared"), plain(ClientJournalState.mealsPrepared()));
        cursor = row(g, columnX, right, cursor, tr("eaten"), plain(ClientJournalState.mealsEaten()));

        cursor = header(g, columnX, right, cursor + 6, tr("completion"), null);
        cursor = labelledBar(g, columnX, right, cursor, tr("dish_discovery"), total <= 0 ? 0F : (float) discovered / total);
        cursor = labelledBar(g, columnX, right, cursor, tr("ingredient_discovery"),
                ingredientTotal <= 0 ? 0F : (float) ingredients / ingredientTotal);
        if (stars[1] == 0) return cursor;
        cursor = labelledBar(g, columnX, right, cursor, tr("stars"), (float) stars[0] / stars[1]);
        // "满星小类 0 / 62 个" — or, with per-dish stars, "精通料理 0 / 1,144 道".
        int groups = stars[1] / Math.max(1, MasteryRank.highestIndex());
        boolean perDish = ClientJournalState.perDishMastery();
        Component full = tr(perDish ? "full_dishes" : "full_groups",
                Component.literal(JournalText.number(stars[2])).withStyle(st -> st.withColor(JournalTheme.TEXT_ACCENT)),
                Component.literal(JournalText.number(groups)).withStyle(st -> st.withColor(JournalTheme.TEXT_DIM)));
        scaled(g, full, columnX, cursor, SMALL, JournalTheme.TEXT_FAINT);
        return cursor+9;
    }

    private static Component fraction(long value, long total) {
        return Component.literal(JournalText.number(value)).withStyle(st -> st.withColor(JournalTheme.TEXT))
                .append(Component.literal(" / " + JournalText.number(total)).withStyle(st -> st.withColor(JournalTheme.TEXT_FAINT)));
    }

    private static Component plain(long value) {
        return Component.literal(JournalText.number(value));
    }

    /** Label on the left, value on the right, one 11px line (as the original overview). */
    private int row(GuiGraphics g, int left, int right, int cursor, Component label, Component value) {

        g.drawString(font(), font().plainSubstrByWidth(label.getString(),Math.max(0,right-left-(JournalText.cozy()?0:font().width(value)+5))), left, cursor, JournalTheme.TEXT_DIM, false);
        if (!JournalText.cozy()) JournalTheme.value(g, font(), value, right, cursor, JournalTheme.TEXT);
        return cursor + 11;
    }

    /** Label + percentage, then the original 5px bar. */
    private int labelledBar(GuiGraphics g, int left, int right, int cursor, Component label, float fraction) {
        g.drawString(font(), label, left, cursor, JournalTheme.TEXT_DIM, false);
        if (!JournalText.cozy())
            JournalTheme.value(g, font(), Component.literal(JournalText.percent(fraction)), right, cursor, JournalTheme.TEXT);
        cursor += 10;
        JournalTheme.bar(g, left, cursor, right - left, 5, fraction, fraction >= 1F);
        return cursor + 9;
    }

    // ----------------------------------------------------------- right column

    private int renderRecent(GuiGraphics g, int columnX, int columnWidth, int startY) {
        int right = columnX + columnWidth;
        int cursor = renderChallenges(g, columnX, right, startY);
        cursor = renderHighlights(g, columnX, right, cursor);
        return renderActivity(g, columnX, right, cursor);
    }

    private int renderHighlights(GuiGraphics g, int columnX, int right, int cursor) {
        List<Packets.RecordView> records = ClientJournalState.records();
        Packets.RecordView mostPrepared = records.stream().filter(r -> r.prepared() > 0L)
                .max(Comparator.comparingLong(Packets.RecordView::prepared)).orElse(null);
        Packets.RecordView mostEaten = records.stream().filter(r -> r.eaten() > 0L)
                .max(Comparator.comparingLong(Packets.RecordView::eaten)).orElse(null);
        if (mostPrepared == null && mostEaten == null) return cursor;
        cursor = header(g, columnX, right, cursor, tr("highlights"), null);
        if (mostPrepared != null) cursor = dishRow(g, columnX, right, cursor, "most_prepared",
                mostPrepared.target(), mostPrepared.prepared());
        if (mostEaten != null) cursor = dishRow(g, columnX, right, cursor, "most_eaten",
                mostEaten.target(), mostEaten.eaten());
        return cursor + 4;
    }

    /** One line: small label, icon (grows on hover), dish name, count. Clicking opens the dish. */
    private int dishRow(GuiGraphics g, int left, int right, int cursor, String labelKey, ResourceLocation dish, long count) {

        int labelW = (int) Math.ceil(font().width(tr(labelKey)) * SMALL);
        scaled(g, tr(labelKey), left, cursor + 3, SMALL, JournalTheme.TEXT_FAINT);
        int iconX = left + Math.max(labelW, 36) + 4;
        boolean hover = mouseX >= left && mouseX < right && mouseY >= cursor && mouseY < cursor + 13;
        growIcon(g, labelKey, JournalText.stackOf(dish), iconX, cursor, hover, ICON);
        g.drawString(font(), font().plainSubstrByWidth(JournalText.nameOf(dish).getString(), Math.max(0, right - iconX - ICON - 40)),
                iconX + ICON + 4, cursor + 2, hover ? JournalTheme.TEXT_ACCENT : JournalTheme.TEXT, false);
        if (!JournalText.cozy()) {
            Component times = Component.literal(JournalText.number(count)).withStyle(s -> s.withColor(JournalTheme.TEXT_ACCENT))
                    .append(Component.translatable("cuisinejournal.statistics.unit_times").withStyle(s -> s.withColor(JournalTheme.TEXT_DIM)));
            JournalTheme.value(g, font(), times, right, cursor + 2, JournalTheme.TEXT);
        }
        hits.add(new Hit(left, cursor, right - left, 13, dish, false));
        return cursor + 14;
    }

    private int renderChallenges(GuiGraphics g, int left, int right, int cursor) {
        List<Packets.ChallengeView> open = ClientJournalState.challenges().stream()
                .filter(challenge -> !challenge.completed() && !challenge.locked())
                .sorted(Comparator.comparingDouble((Packets.ChallengeView c) -> c.goal() <= 0 ? 0
                        : -(double) c.progress() / c.goal()))
                .limit(3).toList();
        if (open.isEmpty()) return cursor;
        cursor = header(g, left, right, cursor, Component.translatable("cuisinejournal.page.challenges"), tr("view_all"));
        // Only "查看全部" opens the challenges page.
        Component more = tr("view_all");
        int moreW = (int) Math.ceil(font().width(more) * SMALL);
        int moreY = cursor - 16;
        boolean moreHover = mouseX >= right - moreW - 2 && mouseX < right + 2 && mouseY >= moreY && mouseY < moreY + 10;
        if (moreHover) scaled(g, more, right - moreW, moreY + 2, SMALL, JournalTheme.TEXT);
        hits.add(new Hit(right - moreW - 2, moreY, moreW + 4, 10, null, true));
        // One fixed column for the "12 / 25" values, sized by the widest, so every bar lines up.
        int valueColumn = 0;
        if (!JournalText.cozy()) for (Packets.ChallengeView challenge : open)
            if (challenge.goal() > 0) valueColumn = Math.max(valueColumn,
                    font().width(challenge.progress() + " / " + challenge.goal()));
        int barW = 34;
        int barX = right - valueColumn - (valueColumn > 0 ? 6 : 0) - barW;
        for (Packets.ChallengeView challenge : open) {

            if (!JournalText.cozy() && challenge.goal() > 0) {
                Component value = Component.literal(String.valueOf(challenge.progress())).withStyle(st -> st.withColor(JournalTheme.TEXT))
                        .append(Component.literal(" / " + challenge.goal()).withStyle(st -> st.withColor(JournalTheme.TEXT_FAINT)));
                JournalTheme.value(g, font(), value, right, cursor, JournalTheme.TEXT);
            }
            Component name = Component.translatable(challenge.titleKey());
            int nameW = barX - left - 6;
            g.drawString(font(), font().plainSubstrByWidth(name.getString(), nameW), left, cursor, JournalTheme.TEXT_DIM, false);
            if (challenge.goal() > 0)
                JournalTheme.bar(g, barX, cursor + 2, barW, 4,
                        (float) challenge.progress() / challenge.goal(), false);
            cursor += 11;
        }
        return cursor;
    }

    private int renderActivity(GuiGraphics g, int left, int right, int cursor) {
        int lines = com.chi__you.cuisinejournal.config.ConfigManager.client().journal.recentActivityLines;
        if (lines == 0) return cursor;
        cursor = header(g, left, right, cursor, tr("recent"), null);
        var folded = ActivityPresentation.fold(ClientJournalState.activity());
        if (folded.isEmpty()) {
            for (var line : font().split(Component.translatable("cuisinejournal.empty.activity"), right - left)) {
                g.drawString(font(), line, left, cursor, JournalTheme.TEXT_FAINT, false);
                cursor += 10;
            }
            return cursor;
        }
        int shown = 0;
        for (ActivityPresentation.Folded item : folded) {
            if (shown >= lines) return cursor;
            Packets.ActivityView entry = item.entry();
            ActivityEntry.Type type = ActivityEntry.Type.byId(entry.type());
            ItemStack icon = activityIcon(type, entry.subject());
            MealStamp stamp = ClientJournalState.ratedDish(entry.subject()) ? ActivityPresentation.stampFor(entry) : null;
            boolean perfect = stamp != null && stamp.perfect();
            if (stamp != null && !icon.isEmpty()) stamp.write(icon);
            int color = perfect ? JournalTheme.PERFECT
                    : important(type) ? JournalTheme.TEXT : JournalTheme.TEXT_DIM;
            int iconX = left;
            boolean linked = entry.subject() != null && isDish(type);
            boolean iconHover = linked && mouseX >= iconX && mouseX < iconX + 10 && mouseY >= cursor - 1 && mouseY < cursor + 9;
            growIcon(g, "activity/" + shown, icon, iconX - 1, cursor - 2, iconHover, 10);
            if (linked) hits.add(new Hit(iconX, cursor - 1, 10, 10, entry.subject(), false, stamp));
            // Day on the right (faint), "×6" in gold before it.
            int rightEdge = right;
            if (entry.day() >= 0) {
                Component day = Component.translatable("cuisinejournal.statistics.on_day", entry.day());
                int dayW = (int) Math.ceil(font().width(day) * SMALL);
                scaled(g, day, right - dayW, cursor + 1, SMALL, JournalTheme.TEXT_FAINT);
                rightEdge -= dayW + 5;
            }
            if (item.count() > 1) {
                Component times = Component.literal("×" + item.count());
                JournalTheme.value(g, font(), times, rightEdge, cursor,
                        perfect ? JournalTheme.PERFECT : JournalTheme.TEXT_ACCENT);
                rightEdge -= font().width(times) + 4;
            }
            Component line = Component.translatable(perfect
                    ? "cuisinejournal.activity.meal_prepared_perfect" : "cuisinejournal.activity." + entry.type(), argumentsFor(entry));
            int textX = iconX + 14;
            String text = line.getString();
            if (font().width(text) > rightEdge - textX)
                text = font().plainSubstrByWidth(text, Math.max(0, rightEdge - textX - font().width("…"))) + "…";
            g.drawString(font(), text, textX, cursor, color, false);
            cursor += 11;
            shown++;
        }
        return cursor;
    }

    private static boolean important(ActivityEntry.Type type) {
        return type != ActivityEntry.Type.MEAL_PREPARED && type != ActivityEntry.Type.INGREDIENT_DISCOVERED;
    }

    private static boolean isDish(ActivityEntry.Type type) {
        return type == ActivityEntry.Type.MEAL_PREPARED || type == ActivityEntry.Type.RECIPE_DISCOVERED
                || type == ActivityEntry.Type.MASTERY_RANK || type == ActivityEntry.Type.MEAL_MASTERED;
    }

    /** The subject's own item where there is one; otherwise a vanilla stand-in for the event. */
    private static ItemStack activityIcon(ActivityEntry.Type type, ResourceLocation subject) {
        if (subject != null && type != ActivityEntry.Type.METHOD_DISCOVERED
                && type != ActivityEntry.Type.CHALLENGE_COMPLETED && type != ActivityEntry.Type.MILESTONE_REACHED
                && type != ActivityEntry.Type.COLLECTION_COMPLETED) {
            ItemStack stack = JournalText.stackOf(subject);
            if (!stack.isEmpty() && !stack.is(Items.AIR)) return stack;
        }
        return new ItemStack(switch (type) {
            case LEVEL_UP -> Items.EXPERIENCE_BOTTLE;
            case CHALLENGE_COMPLETED -> Items.GOLD_INGOT;
            case MILESTONE_REACHED -> Items.GOLDEN_APPLE;
            case COLLECTION_COMPLETED -> Items.CHEST;
            case METHOD_DISCOVERED -> Items.CRAFTING_TABLE;
            case MASTERY_RANK, MEAL_MASTERED -> Items.NETHER_STAR;
            default -> Items.BOWL;
        });
    }

    // ----------------------------------------------------------------- pieces

    /** Section title in gold with a full-width divider underneath (original overview style). */
    private int header(GuiGraphics g, int left, int right, int cursor, Component title, Component note) {
        if (cursor > y) cursor += 4;
        g.drawString(font(), title, left, cursor, JournalTheme.TEXT_ACCENT, false);
        if (note != null) {
            int noteW = (int) Math.ceil(font().width(note) * SMALL);
            scaled(g, note, right - noteW, cursor + 2, SMALL, JournalTheme.TEXT_FAINT);
        }
        JournalTheme.divider(g, left, cursor + 10, right - left);
        return cursor + 16;
    }

    private void growIcon(GuiGraphics g, String slot, ItemStack stack, int ix, int iy, boolean hovered, int size) {
        float t = grow.getOrDefault(slot, 0F);
        t = hovered ? Math.min(1F, t + frameStep) : Math.max(0F, t - frameStep);
        if (t <= 0F) grow.remove(slot); else grow.put(slot, t);
        float eased = 1F - (1F - t) * (1F - t) * (1F - t);
        float scale = (1F + 0.25F * eased) * size / 16F;
        g.pose().pushPose();
        g.pose().translate(ix + size / 2F, iy + size / 2F, t > 0F ? 50 : 0);
        g.pose().scale(scale, scale, 1F);
        g.renderFakeItem(stack, -8, -8);
        g.pose().popPose();
    }

    private void scaled(GuiGraphics g, Component text, int tx, int ty, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(tx, ty, 0);
        g.pose().scale(scale, scale, 1F);
        g.drawString(font(), text, 0, 0, color, false);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0 || screen == null) return false;
        if(mx<x||mx>=x+width||my<y||my>=y+height)return false;
        for (Hit hit : hits) {
            if (!hit.contains(mx, my)) continue;
            if (hit.challenges()) {
                JournalPage challenges = screen.page("challenges");
                if (challenges != null) screen.select(challenges);
                return true;
            }
            if (hit.dish() != null && screen.page("collections") instanceof CollectionsPage collections) {
                CuisineUiSoundCompat.click();
                screen.jump(this, collections);
                if (!collections.openFood(hit.dish())) screen.select(this);
                return true;
            }
        }
        return false;
    }

    @Override
    public Component emptyMessage() {
        return Component.translatable("cuisinejournal.empty.activity");
    }
    @Override public boolean mouseScrolled(double mx,double my,double delta) {
        if(mx<x||mx>=x+width||my<y||my>=y+height)return false;
        overviewScroll=Math.max(0,Math.min(Math.max(0,overviewContentHeight-height),overviewScroll-(int)Math.round(delta*24)));return true;
    }

    /**
     * The arguments one activity line's format string expects. A rank change names the rank
     * as well, and a level-up has no subject — its number is in {@code detail}.
     */
    private static Object[] argumentsFor(Packets.ActivityView entry) {
        Component subject = entry.subject() == null ? Component.empty() : subjectName(entry);
        return switch (ActivityEntry.Type.byId(entry.type())) {
            case MASTERY_RANK -> new Object[]{subject, Component.translatable(
                    MasteryRank.byIndex((int) entry.detail()).translationKey())};
            case LEVEL_UP -> new Object[]{entry.detail()};
            default -> new Object[]{subject};
        };
    }

    private static Component subjectName(Packets.ActivityView entry) {
        ResourceLocation id = entry.subject();
        return switch (ActivityEntry.Type.byId(entry.type())) {
            case METHOD_DISCOVERED -> JournalText.method(id);
            case CHALLENGE_COMPLETED -> Component.translatable(
                    "cuisinejournal.challenge." + id.getNamespace() + "." + id.getPath() + ".title");
            case MILESTONE_REACHED -> Component.translatable(
                    "cuisinejournal.milestone." + id.getNamespace() + "." + id.getPath());
            default -> JournalText.nameOf(id);
        };
    }
}
