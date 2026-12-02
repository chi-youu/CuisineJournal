package com.chi__you.cuisinejournal.client.journal;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Native editing and focus behavior inside a journal field with padded text. */
class JournalInputBox extends EditBox {
    private static final int PAD = 4;
    private final int frameHeight;

    JournalInputBox(Font font, int x, int y, int width, int height, Component label) {
        super(font, x + PAD, y + (height - 8) / 2, Math.max(1, width - 2 * PAD), 8, label);
        frameHeight = height;
        setBordered(false);
    }

    private int frameY() { return getY() - (frameHeight - 8) / 2; }

    @Override public boolean isMouseOver(double x, double y) {
        return visible && active && x >= getX() - PAD && x < getX() + getWidth() + PAD
                && y >= frameY() && y < frameY() + frameHeight;
    }

    @Override protected boolean clicked(double x, double y) { return isMouseOver(x, y); }

    @Override public void renderWidget(GuiGraphics g, int mx, int my, float delta) {
        JournalTheme.field(g, getX() - PAD, frameY(), getWidth() + 2 * PAD, frameHeight,
                isFocused() && active, isMouseOver(mx, my));
        super.renderWidget(g, mx, my, delta);
    }
}
