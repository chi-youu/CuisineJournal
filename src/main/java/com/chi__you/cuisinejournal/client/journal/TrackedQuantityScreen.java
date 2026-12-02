package com.chi__you.cuisinejournal.client.journal;

import com.chi__you.cuisinejournal.network.JournalFeaturePackets;
import com.chi__you.cuisinejournal.network.Network;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class TrackedQuantityScreen extends Screen {
    private final JournalScreen parent;
    private final JournalFeaturePackets.Tracked tracked;
    private EditBox count;
    private Button done;
    private Button cancel;
    private int quantity;

    public TrackedQuantityScreen(JournalScreen parent, JournalFeaturePackets.Tracked tracked) {
        super(Component.translatable("cuisinejournal.tracking.quantity"));
        this.parent = parent;
        this.tracked = tracked;
    }

    @Override
    protected void init() {
        String draft = count == null ? String.valueOf(tracked.target()) : count.getValue();
        int x = width / 2 - 70;
        count = addRenderableWidget(new JournalInputBox(font, x, height / 2 - 10, 140, 20, title));
        count.setMaxLength(4);
        count.setFilter(value -> value.chars().allMatch(c -> c >= '0' && c <= '9'));
        done = quantityButton(x, "gui.done", JournalTheme.Button.PRIMARY, this::apply);
        cancel = quantityButton(width / 2 + 4, "gui.cancel", JournalTheme.Button.NORMAL, this::onClose);
        count.setResponder(this::validate);
        count.setValue(draft);
        validate(draft);
        setInitialFocus(count);
    }

    private Button quantityButton(int x, String key, JournalTheme.Button kind, Runnable action) {
        return addRenderableWidget(new Button(x, height / 2 + 24, 66, 20, Component.translatable(key),
                button -> action.run(), supplier -> supplier.get()) {
            @Override public void renderWidget(GuiGraphics g, int mx, int my, float delta) {
                boolean hover = isHoveredOrFocused();
                JournalTheme.button(g, getX(), getY(), getWidth(), getHeight(), kind, hover, false, active);
                g.drawString(font, getMessage(), getX() + (getWidth() - font.width(getMessage())) / 2,
                        getY() + (getHeight() - 8) / 2, JournalTheme.buttonText(kind, hover, active), false);
            }
        });
    }

    private void validate(String text) {
        quantity = text.isEmpty() ? 0 : Integer.parseInt(text);
        done.active = quantity >= 1 && quantity <= 4096;
    }

    private void apply() {
        if (!done.active) return;
        Network.toServer(new JournalFeaturePackets.Track(tracked.dish(), tracked.recipe(), quantity));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        renderBackground(g, mx, my, delta);
        JournalTheme.panel(g, width / 2 - 94, height / 2 - 50, 188, 104);
        JournalTheme.rounded(g, width / 2 - 84, height / 2 - 42, 3, 12, JournalTheme.TEXT_ACCENT);
        g.drawString(font, title.copy().withStyle(style -> style.withBold(true)), width / 2 - 77,
                height / 2 - 40, JournalTheme.TEXT, false);
        g.drawString(font, Component.translatable("cuisinejournal.tracking.range"), width / 2 - 70,
                height / 2 + 12, JournalTheme.TEXT_FAINT, false);
        count.setTextColor(JournalTheme.TEXT);
        count.render(g, mx, my, delta);
        done.render(g, mx, my, delta);
        cancel.render(g, mx, my, delta);
    }

    @Override
    public boolean keyPressed(int key, int code, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            apply();
            return true;
        }
        return super.keyPressed(key, code, mods);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
