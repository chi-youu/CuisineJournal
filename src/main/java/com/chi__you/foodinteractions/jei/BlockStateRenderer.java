package com.chi__you.foodinteractions.jei;

import com.chi__you.foodinteractions.InteractionBlockDisplay;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mezz.jei.api.ingredients.IIngredientRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** Renders an isometric 3D block model with a tight soft shadow and clean Chinese tooltip. */
public final class BlockStateRenderer implements IIngredientRenderer<ItemStack> {
    private final Block block;
    private final BlockState state;
    private final String statusHint;
    private final int width;
    private final int height;

    public BlockStateRenderer(Block block, BlockState state, String statusHint, int width, int height) {
        this.block = block;
        this.state = state;
        this.statusHint = statusHint;
        this.width = width;
        this.height = height;
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public void render(GuiGraphics g, ItemStack stack) {
        renderBlock(g, state, 0, 0, width, height);
    }

    @Override
    public List<Component> getTooltip(ItemStack stack, TooltipFlag flag) {
        return buildTooltip(block, statusHint);
    }

    public static List<Component> buildTooltip(Block block, String statusHint) {
        List<Component> lines = new ArrayList<>(2);
        lines.add(InteractionBlockDisplay.name(block));
        Component status = InteractionBlockDisplay.statusComponent(statusHint);
        if (status != null) lines.add(status);
        return lines;
    }

    public static void renderBlock(GuiGraphics g, BlockState state, int x, int y, int w, int h) {
        if (state == null || state.isAir()) return;

        double maxY = 1.0;
        double minY = 0.0;
        try {
            VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (!shape.isEmpty()) {
                maxY = Math.max(0.0625, Math.min(1.0, shape.max(Direction.Axis.Y)));
                minY = Math.max(0.0, Math.min(maxY, shape.min(Direction.Axis.Y)));
            }
        } catch (RuntimeException ignored) {}

        boolean flat = maxY < 0.45;
        float scale = flat ? 20.0F : (maxY < 0.75 ? 18.5F : 17.0F);
        float pitch = flat ? 32.0F : 25.0F;
        float centerY = (float) ((minY + maxY) * 0.5);

        int shadowCx = x + w / 2;
        int shadowCy = flat ? (y + h - 3) : (y + h - 1);
        int outerRx = flat ? 11 : 10;
        int outerRy = 3;
        drawSoftEllipse(g, shadowCx, shadowCy, outerRx, outerRy, 0x1E000000);
        drawSoftEllipse(g, shadowCx, shadowCy, Math.max(4, outerRx - 3), 2, 0x2A000000);

        g.flush();
        PoseStack pose = g.pose();
        pose.pushPose();
        try {
            float yAnchor = y + h * 0.50F;
            pose.translate(x + w / 2F, yAnchor, 150.0F);
            // GUI ortho flips Y (det = -1); scaling (s, -s, +s) matches GuiGraphics.renderItem so front faces and depth are exact.
            pose.scale(scale, -scale, scale);
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            pose.mulPose(Axis.YP.rotationDegrees(225.0F));
            pose.translate(-0.5F, -centerY, -0.5F);

            Lighting.setupFor3DItems();
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                    state, pose, g.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            g.flush();
        } catch (RuntimeException ignored) {
        } finally {
            pose.popPose();
            Lighting.setupForFlatItems();
        }
    }

    private static void drawSoftEllipse(GuiGraphics g, int cx, int cy, int rx, int ry, int color) {
        for (int dy = -ry; dy <= ry; dy++) {
            double ny = (dy + 0.0) / (ry + 0.35);
            double span = 1.0 - ny * ny;
            if (span <= 0.0) continue;
            int dx = (int) Math.round(rx * Math.sqrt(span));
            if (dx > 0) g.fill(cx - dx, cy + dy, cx + dx, cy + dy + 1, color);
        }
    }
}
