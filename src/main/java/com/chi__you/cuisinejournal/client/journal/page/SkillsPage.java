package com.chi__you.cuisinejournal.client.journal.page;

import com.chi__you.cuisinejournal.client.ClientJournalState;
import com.chi__you.cuisinejournal.client.compat.CuisineUiSoundCompat;
import com.chi__you.cuisinejournal.client.journal.ClientSkillState;
import com.chi__you.cuisinejournal.client.journal.JournalText;
import com.chi__you.cuisinejournal.client.journal.JournalTheme;
import com.chi__you.cuisinejournal.client.tooltip.NutritionTooltip;
import com.chi__you.cuisinejournal.food.CuisineFoodConfig;
import com.chi__you.cuisinejournal.food.tooltip.TooltipText;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Built-in Culinary Talents page.
 *
 * <p>Left column: a clean summary panel matching the journal's native ruled typography,
 * showing available points, all active bonuses (including separate ordinary/temporary slot squares
 * and dual-color level+talent tooltips on cooking speed & perfect chance), and the reset button
 * with the authentic vanilla experience orb sprite.
 * Right column: a 3x2 grid of portrait cards with direct functional titles, tight unit spacing,
 * vanilla HUD heart icons, and centred [-] / level cells / [+] controls.</p>
 */
public final class SkillsPage extends BasePage {
    private static final int HEADER_H = 18;
    private static final int COL_GAP = 8;
    private static final int CARD_GAP = 6;
    private static final int CARD_H = 104;
    private static final long RESET_CONFIRM_MS = 3500L;

    private static final int XP_TEXT_COLOR = 0xE6E64C;
    private static final int XP_ORB_ENABLED = 0xFFFFFF;
    private static final int XP_ORB_DISABLED = 0x707070;
    private static final int SLOT_ORDINARY_COLOR = 0xFFE8AE3A;
    private static final int SLOT_TEMP_COLOR = 0xFFC48CF0;

    private record Action(int left, int top, int right, int bottom, Runnable run) {
        boolean contains(double mx, double my) { return mx >= left && mx < right && my >= top && my < bottom; }
    }

    private final List<Action> actions = new ArrayList<>();
    private List<Component> tooltip;
    private int scroll;
    private int maxScroll;
    private long resetArmedUntil;

    @Override public String id() { return "skills"; }
    @Override public Component title() { return Component.translatable("cuisinejournal.skills.page_title"); }

    @Override
    public void onHidden() {
        resetArmedUntil = 0L;
        super.onHidden();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        actions.clear();
        tooltip = null;
        ClientSkillState.Snapshot snap = ClientSkillState.current();
        boolean stars = ClientJournalState.starsEnabled();
        int cookingLevel = ClientJournalState.cookingLevel();
        boolean resetArmed = resetArmedUntil > Util.getMillis();
        if (!resetArmed) resetArmedUntil = 0L;

        // --------------------------------------------------------- ruled page heading
        JournalTheme.ruledHeading(g, font(), title(), x, y + 12, width);

        int bodyTop = y + HEADER_H;
        int bodyH = Math.max(40, bottom() - bodyTop);

        // --------------------------------------------------------- split layout (left summary + right 3x2 cards)
        boolean sideBySide = width >= 300;
        int leftW = sideBySide ? Math.max(106, Math.min(118, width * 31 / 100)) : width;
        int rightX = sideBySide ? x + leftW + COL_GAP : x;
        int rightW = sideBySide ? Math.max(120, right() - rightX) : width;

        int gridTop = bodyTop;
        if (sideBySide) {
            renderOverviewPanel(g, snap, cookingLevel, stars, resetArmed, x, bodyTop, leftW, bodyH, mx, my);
        } else {
            int compactH = 98;
            renderOverviewPanel(g, snap, cookingLevel, stars, resetArmed, x, bodyTop, width, compactH, mx, my);
            gridTop = bodyTop + compactH + 6;
        }

        int viewport = Math.max(1, bottom() - gridTop);

        if (!snap.skillsEnabled()) {
            maxScroll = 0;
            scroll = 0;
            int boxH = 34;
            JournalTheme.box(g, rightX, gridTop, rightW, boxH, JournalTheme.CARD, JournalTheme.LINE);
            Component msg = Component.translatable("cuisinejournal.skills.disabled");
            g.drawString(font(), msg, rightX + (rightW - font().width(msg)) / 2, gridTop + 13, JournalTheme.TEXT_DIM, false);
        } else {
            List<ClientSkillState.SkillEntry> visible = snap.visibleEntries(stars);
            int cols = sideBySide ? (rightW >= 216 ? 3 : 2) : (rightW >= 240 ? 3 : 2);
            int cardW = (rightW - CARD_GAP * (cols - 1)) / cols;
            int rows = (visible.size() + cols - 1) / cols;
            int fitH = rows > 0
                    ? Math.max(96, Math.min(114, (viewport - CARD_GAP * Math.max(0, Math.min(2, rows) - 1)) / Math.max(1, Math.min(2, rows))))
                    : CARD_H;
            int cardH = rows <= 2 ? fitH : CARD_H;
            int contentH = rows * cardH + Math.max(0, rows - 1) * CARD_GAP;
            maxScroll = Math.max(0, contentH - viewport);
            scroll = Math.max(0, Math.min(scroll, maxScroll));

            g.enableScissor(rightX, gridTop, rightX + rightW, bottom());
            int originY = gridTop - scroll;
            for (int i = 0; i < visible.size(); i++) {
                int row = i / cols;
                int col = i % cols;
                int cx = rightX + col * (cardW + CARD_GAP);
                int cy = originY + row * (cardH + CARD_GAP);
                if (cy + cardH > gridTop && cy < bottom()) {
                    renderPortraitCard(g, snap, visible.get(i), cookingLevel, gridTop, cx, cy, cardW, cardH, mx, my);
                }
            }
            g.disableScissor();

            if (maxScroll > 0) {
                int thumb = Math.max(8, viewport * viewport / Math.max(1, contentH));
                int top = gridTop + (viewport - thumb) * scroll / maxScroll;
                JournalTheme.scrollbar(g, rightX + rightW + 2, gridTop, 2, viewport, top, thumb, false);
            }
        }

        if (tooltip != null && !tooltip.isEmpty()) {
            g.renderComponentTooltip(font(), JournalTheme.tip(tooltip), mx, my);
        }
    }

    // --------------------------------------------------------- left overview panel

    private void renderOverviewPanel(GuiGraphics g, ClientSkillState.Snapshot snap, int cookingLevel,
                                     boolean stars, boolean resetArmed,
                                     int px, int py, int pw, int ph, int mx, int my) {
        JournalTheme.box(g, px, py, pw, ph, JournalTheme.CARD, JournalTheme.LINE);
        int innerX = px + 7;
        int innerW = pw - 14;
        int rightEdge = innerX + innerW;
        int curY = py + 8;

        // 1. Clean points header row
        int avail = snap.availablePoints();
        boolean ptHover = mx >= px + 4 && mx < px + pw - 4 && my >= curY - 2 && my < curY + 12;
        if (ptHover) {
            JournalTheme.rounded(g, px + 4, curY - 2, pw - 8, 12, JournalTheme.hover(0x14));
        }
        Component ptLabel = Component.translatable("cuisinejournal.skills.panel.points");
        g.drawString(font(), ptLabel, innerX, curY, JournalTheme.TEXT_DIM, false);

        MutableComponent ptVal = Component.literal("❖ ")
                .withStyle(s -> s.withColor(JournalTheme.TEXT_ACCENT & 0xFFFFFF))
                .append(Component.literal(Integer.toString(avail))
                        .withStyle(s -> s.withBold(true).withColor((avail > 0 ? JournalTheme.TEXT_ACCENT : JournalTheme.TEXT_DIM) & 0xFFFFFF)));
        JournalTheme.value(g, font(), ptVal, rightEdge, curY, JournalTheme.TEXT);

        if (ptHover) {
            int totalDishes = Math.max(0, ClientJournalState.dishCount());
            Component pointGlyph = Component.literal("❖")
                    .withStyle(s -> s.withColor(JournalTheme.TEXT_ACCENT & 0xFFFFFF));
            tooltip = List.of(
                    Component.translatable("cuisinejournal.skills.points_tip.title", avail)
                            .withStyle(s -> s.withBold(true).withColor(JournalTheme.TEXT_ACCENT & 0xFFFFFF)),
                    Component.translatable("cuisinejournal.skills.points_source", snap.totalPoints(), totalDishes),
                    Component.translatable("cuisinejournal.skills.points_spent", snap.spentPoints(), pointGlyph)
                            .withStyle(s -> s.withColor(JournalTheme.TEXT_DIM & 0xFFFFFF)),
                    Component.translatable("cuisinejournal.skills.points_tip.source", pointGlyph)
                            .withStyle(s -> s.withColor(JournalTheme.TEXT_DIM & 0xFFFFFF))
            );
        }
        curY += 13;
        JournalTheme.divider(g, innerX, curY, innerW);
        curY += 6;

        // 2. Active bonuses subheading
        Component secTitle = Component.translatable("cuisinejournal.skills.active_bonuses");
        g.drawString(font(), secTitle, innerX, curY, JournalTheme.TEXT_ACCENT, false);
        curY += 12;

        // 3. Complete list of active stats
        int btnH = 15;
        int footerTop = py + ph - 7 - btnH;
        int listBottom = footerTop - 6;

        List<StatRow> rows = collectOverviewStats(snap, cookingLevel, stars);
        int rowStep = Math.max(11, Math.min(14, rows.isEmpty() ? 13 : (listBottom - curY) / rows.size()));
        for (StatRow row : rows) {
            if (curY + 9 > listBottom) break;
            boolean rowHover = mx >= px + 4 && mx < px + pw - 4 && my >= curY - 2 && my < curY + rowStep - 2;
            if (rowHover) {
                JournalTheme.rounded(g, px + 4, curY - 2, pw - 8, Math.min(12, rowStep), JournalTheme.hover(0x14));
            }

            int maxLabelW = innerW - 32;
            int labelW = font().width(row.label);
            if (labelW <= maxLabelW) {
                g.drawString(font(), row.label, innerX, curY, JournalTheme.TEXT_DIM, false);
            } else {
                float lsc = Math.max(0.78F, maxLabelW / (float) labelW);
                g.pose().pushPose();
                g.pose().translate(innerX, curY + (1F - lsc) * 4F, 0);
                g.pose().scale(lsc, lsc, 1F);
                g.drawString(font(), row.label, 0, 0, JournalTheme.TEXT_DIM, false);
                g.pose().popPose();
                labelW = Math.round(labelW * lsc);
            }

            int maxValW = Math.max(20, innerW - labelW - 4);
            if (row.slotSquares >= 0) {
                renderSlotSquares(g, rightEdge, curY + 2, maxValW, row.slotSquares, row.squareColor);
            } else if (row.value != null) {
                int valW = font().width(row.value);
                if (valW <= maxValW) {
                    g.drawString(font(), row.value, rightEdge - valW, curY, JournalTheme.TEXT, false);
                } else {
                    float sc = Math.max(0.75F, maxValW / (float) valW);
                    g.pose().pushPose();
                    g.pose().translate(rightEdge - valW * sc, curY + (1F - sc) * 4F, 0);
                    g.pose().scale(sc, sc, 1F);
                    g.drawString(font(), row.value, 0, 0, JournalTheme.TEXT, false);
                    g.pose().popPose();
                }
            }

            if (rowHover && row.tip != null) {
                tooltip = row.tip;
            }
            curY += rowStep;
        }

        // 4. Footer: Reset button (full width, authentic vanilla XP orb + level count)
        if (snap.skillsEnabled()) {
            JournalTheme.divider(g, innerX, footerTop - 5, innerW);
            renderResetButton(g, snap, resetArmed, innerX, footerTop, innerW, btnH, mx, my);
        }
    }

    /** Renders right-aligned 5x5 coloured slot squares (or falls back to number if count overflows). */
    private void renderSlotSquares(GuiGraphics g, int rightEdge, int topY, int maxW, int count, int color) {
        if (count <= 0) {
            // Single empty hollow 5x5 square when capacity is 0
            JournalTheme.box(g, rightEdge - 5, topY, 5, 5, JournalTheme.WELL, JournalTheme.LINE_STRONG);
            return;
        }
        int box = 5;
        int gap = 2;
        int needed = count * box + (count - 1) * gap;
        if (needed > maxW) {
            String txt = Integer.toString(count);
            g.drawString(font(), txt, rightEdge - font().width(txt), topY - 2, color, false);
            return;
        }
        int startX = rightEdge - needed;
        int fill = (color & 0xFFFFFF) | 0x45000000;
        int border = (color & 0xFFFFFF) | 0xFF000000;
        for (int i = 0; i < count; i++) {
            JournalTheme.box(g, startX + i * (box + gap), topY, box, box, fill, border);
        }
    }

    private record StatRow(Component label, Component value, int slotSquares, int squareColor, List<Component> tip) {
        static StatRow text(Component label, Component value, List<Component> tip) {
            return new StatRow(label, value, -1, 0, tip);
        }
        static StatRow squares(Component label, int count, int color, List<Component> tip) {
            return new StatRow(label, null, count, color, tip);
        }
    }

    private List<StatRow> collectOverviewStats(ClientSkillState.Snapshot snap, int cookingLevel, boolean stars) {
        List<StatRow> rows = new ArrayList<>();

        // Health (actual total in half-heart HP points + vanilla half-heart icon)
        double healthBonus = snap.skillValue(ClientSkillState.ID_HEALTH, stars);
        double healthTotal = baseHealthPoints(snap.valheimMode()) + healthBonus;
        boolean healthOn = healthBonus > 1e-6;
        rows.add(StatRow.text(
                Component.translatable("cuisinejournal.skills.stat.health"),
                Component.literal(ClientSkillState.compactDecimal(healthTotal))
                        .withStyle(s -> s.withColor((healthOn ? JournalTheme.TEXT : JournalTheme.TEXT_DIM) & 0xFFFFFF))
                        .append(thinGap())
                        .append(TooltipText.vanillaHeart(0xFFFFFF)),
                null));

        if (snap.valheimMode()) {
            var synced = ClientJournalState.skills();
            int main = synced != null && synced.valheimMode() && synced.ordinarySlots() > 0
                    ? synced.ordinarySlots()
                    : baseMainSlots() + (int) Math.round(snap.skillValue(ClientSkillState.ID_MAIN_SLOTS, stars));
            int temp = synced != null && synced.valheimMode()
                    ? synced.temporarySlots()
                    : baseTempSlots() + (int) Math.round(snap.skillValue(ClientSkillState.ID_TEMP_SLOTS, stars));
            rows.add(StatRow.squares(
                    Component.translatable("cuisinejournal.skills.stat.main_slots"),
                    main,
                    SLOT_ORDINARY_COLOR,
                    List.of(Component.translatable("cuisinejournal.skills.tip.slot_count",
                            Component.translatable("cuisinejournal.skills.stat.main_slots"), main))));
            rows.add(StatRow.squares(
                    Component.translatable("cuisinejournal.skills.stat.temp_slots"),
                    temp,
                    SLOT_TEMP_COLOR,
                    List.of(Component.translatable("cuisinejournal.skills.tip.slot_count",
                            Component.translatable("cuisinejournal.skills.stat.temp_slots"), temp))));
        } else {
            var synced = ClientJournalState.skills();
            int appBonus = (int) Math.round(snap.skillValue(ClientSkillState.ID_APPETITE, stars));
            int appTotal = synced != null && !synced.valheimMode() && synced.hungerCap() > 0
                    ? synced.hungerCap()
                    : 20 + appBonus;
            boolean appOn = appBonus > 0;
            rows.add(StatRow.text(
                    Component.translatable("cuisinejournal.skills.stat.appetite"),
                    Component.literal(Integer.toString(appTotal))
                            .withStyle(s -> s.withColor((appOn ? JournalTheme.TEXT : JournalTheme.TEXT_DIM) & 0xFFFFFF))
                            .append(thinGap())
                            .append(Component.literal("\uE100")
                                    .withStyle(s -> s.withFont(NutritionTooltip.FONT).withColor(0xFFFFFF))),
                    List.of(Component.translatable("cuisinejournal.skills.entry.appetite.desc")
                            .withStyle(s -> s.withColor(JournalTheme.TEXT_DIM & 0xFFFFFF)))));
        }

        // Cooking speed: tooltip shows dual-color [levelPassive] + [skillBonus] (no Lv.51 cap prose)
        double speedPassive = snap.passiveCookingSpeed(cookingLevel);
        double speedSkill = snap.skillValue(ClientSkillState.ID_COOKING_SPEED, stars);
        double speedTotal = speedPassive + speedSkill;
        boolean speedOn = speedTotal > 1e-6;
        rows.add(StatRow.text(
                Component.translatable("cuisinejournal.skills.stat.speed"),
                Component.literal(speedOn ? "+" + ClientSkillState.compactDecimal(speedTotal * 100.0) + "%" : "0%")
                        .withStyle(s -> s.withColor((speedOn ? JournalTheme.TEXT : JournalTheme.TEXT_FAINT) & 0xFFFFFF)),
                List.of(
                        Component.translatable("cuisinejournal.skills.stat.speed")
                                .withStyle(s -> s.withBold(true).withColor(JournalTheme.TEXT_ACCENT & 0xFFFFFF)),
                        dualBonusLine(speedPassive * 100.0, speedSkill * 100.0))));

        // Perfect chance: tooltip shows dual-color [levelPassive] + [skillBonus] (no Lv.51 cap prose)
        if (stars) {
            double perfPassive = snap.passivePerfectChance(cookingLevel, true);
            double perfSkill = snap.skillValue(ClientSkillState.ID_PERFECT_CHANCE, true);
            double perfTotal = perfPassive + perfSkill;
            boolean perfOn = perfTotal > 1e-6;
            rows.add(StatRow.text(
                    Component.translatable("cuisinejournal.skills.stat.perfect"),
                    Component.literal(perfOn ? "+" + ClientSkillState.compactDecimal(perfTotal * 100.0) + "%" : "0%")
                            .withStyle(s -> s.withColor((perfOn ? JournalTheme.TEXT : JournalTheme.TEXT_FAINT) & 0xFFFFFF)),
                    List.of(
                            Component.translatable("cuisinejournal.skills.stat.perfect")
                                    .withStyle(s -> s.withBold(true).withColor(JournalTheme.TEXT_ACCENT & 0xFFFFFF)),
                            dualBonusLine(perfPassive * 100.0, perfSkill * 100.0))));
        }

        // Eating speed (进食速度)
        double eating = snap.skillValue(ClientSkillState.ID_EATING_SPEED, stars);
        boolean eatOn = eating > 1e-6;
        rows.add(StatRow.text(
                Component.translatable("cuisinejournal.skills.stat.eating"),
                Component.literal(eatOn ? "-" + ClientSkillState.compactDecimal(eating * 100.0) + "%" : "0%")
                        .withStyle(s -> s.withColor((eatOn ? JournalTheme.TEXT : JournalTheme.TEXT_FAINT) & 0xFFFFFF)),
                null));

        // Mode utility: saturation regen (Vanilla always) or temp duration (Valheim ONLY when experimentalEnabled)
        if (!snap.valheimMode()) {
            double regen = snap.skillValue(ClientSkillState.ID_SATURATION_REGEN, stars);
            boolean regenOn = regen > 1e-6;
            rows.add(StatRow.text(
                    Component.translatable("cuisinejournal.skills.stat.regen"),
                    Component.literal(regenOn ? "+" + ClientSkillState.compactDecimal(regen * 100.0) + "%" : "0%")
                            .withStyle(s -> s.withColor((regenOn ? JournalTheme.TEXT : JournalTheme.TEXT_FAINT) & 0xFFFFFF)),
                    null));
        } else if (snap.experimentalEnabled()) {
            double tempSec = 10.0 + snap.skillValue(ClientSkillState.ID_TEMP_DURATION, stars);
            boolean tempBoosted = snap.skillValue(ClientSkillState.ID_TEMP_DURATION, stars) > 1e-6;
            rows.add(StatRow.text(
                    Component.translatable("cuisinejournal.skills.stat.temp_duration"),
                    Component.literal(ClientSkillState.compactDecimal(tempSec) + "s")
                            .withStyle(s -> s.withColor((tempBoosted ? JournalTheme.TEXT : JournalTheme.TEXT_FAINT) & 0xFFFFFF)),
                    null));
        }

        // Experimental food shield (when enabled, raw HP points)
        if (snap.experimentalEnabled()) {
            double shield = snap.skillValue(ClientSkillState.ID_FOOD_SHIELD, stars);
            boolean shieldOn = shield > 1e-6;
            rows.add(StatRow.text(
                    Component.translatable("cuisinejournal.skills.stat.shield"),
                    Component.literal(shieldOn ? ClientSkillState.compactDecimal(shield) : "0")
                            .withStyle(s -> s.withColor((shieldOn ? JournalTheme.PERFECT : JournalTheme.TEXT_FAINT) & 0xFFFFFF))
                            .append(thinGap())
                            .append(TooltipText.vanillaHeart(shieldOn ? 0xFFFFFF : 0x787878)),
                    null));
        }

        return rows;
    }

    /** Formats [levelBonus%] (gold) + [skillBonus%] (green) cleanly on a single line. */
    private static Component dualBonusLine(double levelPct, double skillPct) {
        String lvStr = "+" + ClientSkillState.compactDecimal(levelPct) + "%";
        String skStr = "+" + ClientSkillState.compactDecimal(skillPct) + "%";
        return Component.empty()
                .append(Component.literal(lvStr).withStyle(s -> s.withColor(JournalTheme.TEXT_ACCENT & 0xFFFFFF)))
                .append(Component.literal(" + ").withStyle(s -> s.withColor(JournalTheme.TEXT_FAINT & 0xFFFFFF)))
                .append(Component.literal(skStr).withStyle(s -> s.withColor(JournalTheme.TEXT_GOOD & 0xFFFFFF)));
    }

    /** 1px thin space from NutritionTooltip.FONT so numbers and icons sit snugly without wide ASCII spaces. */
    private static MutableComponent thinGap() {
        return Component.literal("\uE102").withStyle(s -> s.withFont(NutritionTooltip.FONT));
    }

    private void renderResetButton(GuiGraphics g, ClientSkillState.Snapshot snap, boolean armed,
                                   int bx, int by, int bw, int bh, int mx, int my) {
        boolean hasSpent = snap.spentPoints() > 0;
        boolean hasXp = hasEnoughXp(snap.resetXpCost());
        boolean enabled = hasSpent && hasXp;
        Action area = new Action(bx, by, bx + bw, by + bh, () -> {
            if (!enabled) return;
            CuisineUiSoundCompat.click();
            if (armed) {
                resetArmedUntil = 0L;
                ClientSkillState.requestReset();
            } else {
                resetArmedUntil = Util.getMillis() + RESET_CONFIRM_MS;
            }
        });
        actions.add(area);
        boolean hover = enabled && area.contains(mx, my);
        JournalTheme.Button kind = armed ? JournalTheme.Button.DANGER : JournalTheme.Button.NORMAL;
        JournalTheme.button(g, bx, by, bw, bh, kind, hover, false, enabled);
        int textColor = JournalTheme.buttonText(kind, hover, enabled);

        MutableComponent label = Component.translatable(armed ? "cuisinejournal.skills.reset.confirm_short" : "cuisinejournal.skills.reset")
                .withStyle(s -> s.withColor(textColor & 0xFFFFFF));
        if (snap.resetXpCost() > 0) {
            int orbTint = armed ? (hasXp ? XP_ORB_ENABLED : JournalTheme.DANGER)
                    : (enabled ? XP_ORB_ENABLED : XP_ORB_DISABLED);
            int numTint = armed ? (hasXp ? XP_TEXT_COLOR : JournalTheme.DANGER)
                    : (enabled ? XP_TEXT_COLOR : JournalTheme.TEXT_DISABLED);
            label.append(Component.literal(" "))
                    .append(xpBadge(snap.resetXpCost(), orbTint, numTint));
        }
        g.drawString(font(), label, bx + (bw - font().width(label)) / 2, by + (bh - font().lineHeight) / 2 + 1, textColor, false);

        if (area.contains(mx, my)) {
            List<Component> lines = new ArrayList<>();
            if (!hasSpent) {
                lines.add(Component.translatable("cuisinejournal.skills.reset.empty"));
            } else {
                lines.add(Component.translatable("cuisinejournal.skills.reset.tip", snap.resetXpCost()));
                if (!hasXp) {
                    lines.add(Component.translatable("cuisinejournal.skills.tip.xp_shortfall", snap.resetXpCost())
                            .withStyle(s -> s.withColor(JournalTheme.DANGER & 0xFFFFFF)));
                } else if (!armed) {
                    lines.add(Component.translatable("cuisinejournal.skills.reset.click_again")
                            .withStyle(s -> s.withColor(JournalTheme.TEXT_DIM & 0xFFFFFF)));
                }
            }
            tooltip = lines;
        }
    }

    // --------------------------------------------------------- right portrait cards

    private void renderPortraitCard(GuiGraphics g, ClientSkillState.Snapshot snap, ClientSkillState.SkillEntry entry,
                                    int cookingLevel, int clipTop, int cx, int cy, int cw, int ch, int mx, int my) {
        boolean inClip = my >= clipTop && my < bottom();
        boolean cardHover = inClip && mx >= cx && mx < cx + cw && my >= cy && my < cy + ch;
        boolean maxed = entry.maxed();
        boolean levelLocked = !maxed && cookingLevel < entry.requiredCookingLevel();
        boolean affordable = !maxed && snap.availablePoints() >= entry.nextCost();
        boolean canUpgrade = !maxed && !levelLocked && affordable;
        boolean hasDowngradeXp = hasEnoughXp(snap.downgradeXpCost());
        boolean canDowngrade = entry.level() > 0 && ClientSkillState.hasDowngradeHandler() && hasDowngradeXp;
        boolean experimental = entry.group() == ClientSkillState.Group.EXPERIMENTAL;

        int fill = cardHover ? JournalTheme.over(JournalTheme.CARD, JournalTheme.hover(0x10)) : JournalTheme.CARD;
        int border = maxed ? JournalTheme.GOOD_DEEP
                : experimental ? JournalTheme.PERFECT
                : cardHover ? JournalTheme.LINE_HOVER : JournalTheme.LINE;
        JournalTheme.box(g, cx, cy, cw, ch, fill, border);

        int centerX = cx + cw / 2;

        // 1. Centered 16px native item icon + clean direct title
        g.renderFakeItem(iconStack(entry.iconItemId()), centerX - 8, cy + 7);
        Component name = Component.translatable("cuisinejournal.skills.entry." + entry.id());
        String fittedName = font().plainSubstrByWidth(name.getString(), cw - 8);
        g.drawString(font(), fittedName, centerX - font().width(fittedName) / 2, cy + 27,
                maxed ? JournalTheme.TEXT_ACCENT : JournalTheme.TEXT, false);

        JournalTheme.divider(g, cx + 8, cy + 39, cw - 16);

        // 2. Middle value zone: clean single-line current -> next
        int btnSize = 13;
        int bottomY = cy + ch - 6 - btnSize;
        int metaRowY = bottomY - 9;
        int valueZoneBottom = metaRowY - 2;
        int valueY = cy + 40 + Math.max(2, (valueZoneBottom - (cy + 40) - font().lineHeight) / 2);

        Component valueLine;
        if (levelLocked) {
            valueLine = Component.translatable("cuisinejournal.skills.locked_level", entry.requiredCookingLevel())
                    .withStyle(s -> s.withColor(JournalTheme.DANGER & 0xFFFFFF));
        } else if (maxed) {
            valueLine = formatCardValue(snap, entry, false, JournalTheme.TEXT_GOOD, true);
        } else {
            MutableComponent cur = formatCardValue(snap, entry, false,
                    entry.level() > 0 ? JournalTheme.TEXT : JournalTheme.TEXT_DIM, false);
            MutableComponent arrow = Component.literal(" → ").withStyle(s -> s.withColor(JournalTheme.TEXT_FAINT & 0xFFFFFF));
            MutableComponent next = formatCardValue(snap, entry, true, JournalTheme.TEXT_ACCENT, true);
            valueLine = cur.append(arrow).append(next);
        }
        drawCenteredFitted(g, valueLine, centerX, valueY, cw - 10);

        // 3. Bottom control row: boxed [-]  [level cells / bar]  boxed [+]
        int minusX = cx + 6;
        int plusX = cx + cw - 6 - btnSize;
        int meterX = minusX + btnSize + 4;
        int meterW = Math.max(12, plusX - 4 - meterX);
        int barY = bottomY + (btnSize - 5) / 2;

        // 3a. Upgrade point cost centred neatly above [+]
        if (!maxed) {
            int ptColor = levelLocked ? JournalTheme.TEXT_FAINT
                    : (affordable ? JournalTheme.TEXT_ACCENT : JournalTheme.TEXT_DIM);
            MutableComponent costBadge = Component.literal("❖" + entry.nextCost())
                    .withStyle(s -> s.withColor(ptColor & 0xFFFFFF));
            float sc = 0.78F;
            int badgeW = Math.round(font().width(costBadge) * sc);
            int plusCenter = plusX + btnSize / 2;
            int badgeX = Math.max(cx + 4, Math.min(cx + cw - 3 - badgeW, plusCenter - badgeW / 2));
            g.pose().pushPose();
            g.pose().translate(badgeX, metaRowY, 0);
            g.pose().scale(sc, sc, 1F);
            g.drawString(font(), costBadge, 0, 0, ptColor, false);
            g.pose().popPose();
        } else {
            Component maxTag = Component.translatable("cuisinejournal.skills.btn.max")
                    .withStyle(s -> s.withColor(JournalTheme.TEXT_GOOD & 0xFFFFFF));
            float sc = 0.75F;
            int tagW = Math.round(font().width(maxTag) * sc);
            int plusCenter = plusX + btnSize / 2;
            int tagX = Math.max(cx + 4, Math.min(cx + cw - 3 - tagW, plusCenter - tagW / 2));
            g.pose().pushPose();
            g.pose().translate(tagX, metaRowY, 0);
            g.pose().scale(sc, sc, 1F);
            g.drawString(font(), maxTag, 0, 0, JournalTheme.TEXT_GOOD, false);
            g.pose().popPose();
        }

        // 3b. Compact Lv count centred right above the progress bar when maxLevel > 6
        if (entry.maxLevel() > 6) {
            String lvTxt = entry.level() + "/" + entry.maxLevel();
            float sc = 0.75F;
            int lvW = Math.round(font().width(lvTxt) * sc);
            int lvX = meterX + (meterW - lvW) / 2;
            g.pose().pushPose();
            g.pose().translate(lvX, metaRowY + 1, 0);
            g.pose().scale(sc, sc, 1F);
            g.drawString(font(), lvTxt, 0, 0, maxed ? JournalTheme.TEXT_ACCENT : JournalTheme.TEXT_FAINT, false);
            g.pose().popPose();
        }

        // 3c. Boxed [-] button (pixel-centred glyph)
        Action minusArea = new Action(Math.max(cx, minusX), Math.max(clipTop, bottomY),
                Math.min(cx + cw, minusX + btnSize), Math.min(bottom(), bottomY + btnSize), () -> {
            if (!canDowngrade) return;
            CuisineUiSoundCompat.click();
            resetArmedUntil = 0L;
            ClientSkillState.requestDowngrade(entry.id());
        });
        actions.add(minusArea);
        boolean minusHover = canDowngrade && minusArea.contains(mx, my);
        JournalTheme.button(g, minusX, bottomY, btnSize, btnSize, JournalTheme.Button.NORMAL, minusHover, false, canDowngrade);
        int minusColor = JournalTheme.buttonText(JournalTheme.Button.NORMAL, minusHover, canDowngrade);
        drawPixelMinus(g, minusX + btnSize / 2, bottomY + btnSize / 2, minusColor);

        // 3d. Boxed [+] button (pixel-centred glyph)
        Action plusArea = new Action(Math.max(cx, plusX), Math.max(clipTop, bottomY),
                Math.min(cx + cw, plusX + btnSize), Math.min(bottom(), bottomY + btnSize), () -> {
            if (!canUpgrade) return;
            CuisineUiSoundCompat.click();
            resetArmedUntil = 0L;
            ClientSkillState.requestUpgrade(entry.id());
        });
        actions.add(plusArea);
        boolean plusHover = canUpgrade && plusArea.contains(mx, my);
        JournalTheme.Button plusKind = canUpgrade ? JournalTheme.Button.PRIMARY : JournalTheme.Button.NORMAL;
        JournalTheme.button(g, plusX, bottomY, btnSize, btnSize, plusKind, plusHover, false, canUpgrade);
        int plusColor = JournalTheme.buttonText(plusKind, plusHover, canUpgrade);
        drawPixelPlus(g, plusX + btnSize / 2, bottomY + btnSize / 2, plusColor);

        // 3e. Middle level cells / progress bar
        renderLevelCells(g, meterX, barY, meterW, 5, entry.level(), entry.maxLevel());

        // Tooltip priority: [-] button > [+] button > card body
        if (inClip && minusArea.contains(mx, my)) {
            tooltip = buildDowngradeTooltip(snap, entry);
        } else if (inClip && plusArea.contains(mx, my)) {
            tooltip = buildUpgradeTooltip(snap, entry, cookingLevel);
        } else if (cardHover) {
            tooltip = buildCardTooltip(snap, entry, cookingLevel);
        }
    }

    private static void drawPixelMinus(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy, cx + 3, cy + 1, color);
    }

    private static void drawPixelPlus(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy, cx + 3, cy + 1, color);
        g.fill(cx, cy - 2, cx + 1, cy + 3, color);
    }

    private void renderLevelCells(GuiGraphics g, int bx, int by, int bw, int bh, int level, int maxLevel) {
        if (maxLevel > 0 && maxLevel <= 6) {
            int gap = 2;
            int cellW = Math.max(3, (bw - gap * (maxLevel - 1)) / maxLevel);
            int totalW = cellW * maxLevel + gap * (maxLevel - 1);
            int startX = bx + (bw - totalW) / 2;
            for (int i = 0; i < maxLevel; i++) {
                int sx = startX + i * (cellW + gap);
                boolean filled = i < level;
                int fill = filled ? (level >= maxLevel ? JournalTheme.TEXT_ACCENT : JournalTheme.TEXT_GOOD) : JournalTheme.WELL;
                int border = filled ? fill : JournalTheme.LINE_STRONG;
                JournalTheme.box(g, sx, by, cellW, bh, fill, border);
            }
            return;
        }
        float ratio = maxLevel <= 0 ? 0F : (float) level / maxLevel;
        JournalTheme.bar(g, bx, by + 1, bw, 4, ratio, level >= maxLevel);
    }

    private void drawCenteredFitted(GuiGraphics g, Component text, int centerX, int yPos, int maxW) {
        int w = font().width(text);
        if (w <= maxW) {
            g.drawString(font(), text, centerX - w / 2, yPos, JournalTheme.TEXT, false);
            return;
        }
        float scale = Math.max(0.75F, maxW / (float) Math.max(1, w));
        g.pose().pushPose();
        g.pose().translate(centerX - (w * scale) / 2F, yPos + (1F - scale) * 4F, 0);
        g.pose().scale(scale, scale, 1F);
        g.drawString(font(), text, 0, 0, JournalTheme.TEXT, false);
        g.pose().popPose();
    }

    private static MutableComponent xpBadge(int levels, int orbTint, int textColor) {
        return Component.empty()
                .append(TooltipText.xpOrb(orbTint))
                .append(thinGap())
                .append(Component.literal(Integer.toString(levels))
                        .withStyle(s -> s.withColor(textColor & 0xFFFFFF)));
    }

    private static int baseMainSlots() {
        return CuisineFoodConfig.SPEC.isLoaded() ? CuisineFoodConfig.MAX_FOOD_SLOTS.get() : 2;
    }

    private static int baseTempSlots() {
        return CuisineFoodConfig.SPEC.isLoaded() ? CuisineFoodConfig.BASE_TEMPORARY_SLOTS.get() : 0;
    }

    private static double baseHealthPoints(boolean valheim) {
        if (!valheim) return 20.0;
        return CuisineFoodConfig.SPEC.isLoaded() ? CuisineFoodConfig.STARTING_HEARTS.get() * 2.0 : 10.0;
    }

    /**
     * Capacity/cap skills (health, appetite, main/temp slots, temp duration) display "current -> upgraded"
     * in unified point/slot units (e.g. 20 -> 22, 10 -> 12, 20 -> 24, 2 -> 3, 0 -> 1, 10s -> 12.5s).
     * Percentage bonus skills keep pure talent increments (e.g. 0% -> +15%).
     */
    private static MutableComponent formatCardValue(ClientSkillState.Snapshot snap, ClientSkillState.SkillEntry entry,
                                                    boolean nextStep, int color, boolean showUnit) {
        double delta = nextStep ? entry.nextTotalValue() : entry.totalValue();
        double step = nextStep ? entry.valuePerLevel() : 0.0;
        String plain = switch (entry.id()) {
            case ClientSkillState.ID_HEALTH -> ClientSkillState.compactDecimal(baseHealthPoints(snap.valheimMode()) + delta);
            case ClientSkillState.ID_APPETITE -> {
                var synced = ClientJournalState.skills();
                long cur = synced != null && !synced.valheimMode() && synced.hungerCap() > 0
                        ? synced.hungerCap()
                        : Math.round(20.0 + entry.totalValue());
                yield Long.toString(cur + Math.round(step));
            }
            case ClientSkillState.ID_MAIN_SLOTS -> {
                var synced = ClientJournalState.skills();
                long cur = synced != null && synced.valheimMode() && synced.ordinarySlots() > 0
                        ? synced.ordinarySlots()
                        : baseMainSlots() + Math.round(entry.totalValue());
                yield Long.toString(cur + Math.round(step));
            }
            case ClientSkillState.ID_TEMP_SLOTS -> {
                var synced = ClientJournalState.skills();
                long cur = synced != null && synced.valheimMode()
                        ? synced.temporarySlots()
                        : baseTempSlots() + Math.round(entry.totalValue());
                yield Long.toString(cur + Math.round(step));
            }
            case ClientSkillState.ID_TEMP_DURATION -> ClientSkillState.compactDecimal(10.0 + delta) + "s";
            default -> ClientSkillState.formatPlainValue(delta, entry.format());
        };
        MutableComponent base = Component.literal(plain).withStyle(s -> s.withColor(color & 0xFFFFFF));
        if (!showUnit) return base;
        if (entry.format() == ClientSkillState.ValueFormat.FLAT || entry.format() == ClientSkillState.ValueFormat.SHIELD) {
            return base.append(thinGap()).append(TooltipText.vanillaHeart(0xFFFFFF));
        }
        if (entry.format() == ClientSkillState.ValueFormat.DUAL_NUTRITION) {
            return base.append(thinGap())
                    .append(Component.literal("\uE100\uE101")
                            .withStyle(s -> s.withFont(NutritionTooltip.FONT).withColor(0xFFFFFF)));
        }
        return base;
    }

    private List<Component> buildCardTooltip(ClientSkillState.Snapshot snap, ClientSkillState.SkillEntry entry, int cookingLevel) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("cuisinejournal.skills.entry." + entry.id())
                .withStyle(s -> s.withBold(true).withColor(JournalTheme.TEXT_ACCENT & 0xFFFFFF)));
        lines.add(Component.translatable("cuisinejournal.skills.entry." + entry.id() + ".desc")
                .withStyle(s -> s.withColor(JournalTheme.TEXT_DIM & 0xFFFFFF)));
        lines.add(Component.translatable("cuisinejournal.skills.tip.level_count", entry.level(), entry.maxLevel()));
        if (!entry.maxed() && cookingLevel < entry.requiredCookingLevel()) {
            lines.add(Component.translatable("cuisinejournal.skills.locked_level", entry.requiredCookingLevel())
                    .withStyle(s -> s.withColor(JournalTheme.DANGER & 0xFFFFFF)));
        }
        return lines;
    }

    private List<Component> buildUpgradeTooltip(ClientSkillState.Snapshot snap, ClientSkillState.SkillEntry entry, int cookingLevel) {
        List<Component> lines = new ArrayList<>();
        if (entry.maxed()) {
            lines.add(Component.translatable("cuisinejournal.skills.tip.maxed")
                    .withStyle(s -> s.withColor(JournalTheme.TEXT_GOOD & 0xFFFFFF)));
            return lines;
        }
        lines.add(Component.translatable("cuisinejournal.skills.tip.upgrade_cost", entry.nextCost()));
        if (cookingLevel < entry.requiredCookingLevel()) {
            lines.add(Component.translatable("cuisinejournal.skills.locked_level", entry.requiredCookingLevel())
                    .withStyle(s -> s.withColor(JournalTheme.DANGER & 0xFFFFFF)));
        } else if (snap.availablePoints() < entry.nextCost()) {
            int need = entry.nextCost() - snap.availablePoints();
            lines.add(Component.translatable("cuisinejournal.skills.tip.shortfall", need, need)
                    .withStyle(s -> s.withColor(JournalTheme.DANGER & 0xFFFFFF)));
        }
        return lines;
    }

    private List<Component> buildDowngradeTooltip(ClientSkillState.Snapshot snap, ClientSkillState.SkillEntry entry) {
        if (entry.level() <= 0) {
            return List.of(Component.translatable("cuisinejournal.skills.tip.downgrade_empty")
                    .withStyle(s -> s.withColor(JournalTheme.TEXT_DIM & 0xFFFFFF)));
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("cuisinejournal.skills.tip.downgrade_cost",
                entry.refundPoints(), snap.downgradeXpCost()));
        if (!hasEnoughXp(snap.downgradeXpCost())) {
            lines.add(Component.translatable("cuisinejournal.skills.tip.xp_shortfall", snap.downgradeXpCost())
                    .withStyle(s -> s.withColor(JournalTheme.DANGER & 0xFFFFFF)));
        }
        return lines;
    }

    private static boolean hasEnoughXp(int requiredLevels) {
        if (requiredLevels <= 0) return true;
        Minecraft mc = Minecraft.getInstance();
        var player = mc == null ? null : mc.player;
        return player == null || player.isCreative() || player.experienceLevel >= requiredLevels;
    }

    private static ItemStack iconStack(String itemId) {
        ResourceLocation id = itemId == null ? null : ResourceLocation.tryParse(itemId);
        ItemStack stack = id == null ? ItemStack.EMPTY : JournalText.stackOf(id);
        return stack.isEmpty() ? new ItemStack(Items.BOOK) : stack;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        for (Action action : actions) {
            if (action.contains(mx, my)) {
                actions.clear();
                action.run().run();
                return true;
            }
        }
        if (resetArmedUntil > 0L) resetArmedUntil = 0L;
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (mx < x || mx >= right() || my < y + HEADER_H || my >= bottom()) return false;
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(delta * 24)));
        actions.clear();
        return true;
    }
}
