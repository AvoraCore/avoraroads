// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.avoracore.avoraroads.traffic.PoleMountedBlock;
import io.github.avoracore.avoraroads.traffic.PoleSignBlock;
import io.github.avoracore.avoraroads.traffic.PoleSignBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Draws the number of a speed limit or route sign on its front face. */
public class PoleSignRenderer implements BlockEntityRenderer<PoleSignBlockEntity> {
    /** Text scale: 3 characters span about half a block. */
    private static final float SCALE = 0.65F / 24F;
    private final Font font;

    public PoleSignRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    /** Vanilla stops at 64 blocks, where the sign itself is still visible. */
    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public void render(PoleSignBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay, Vec3 camera) {
        BlockState state = be.getBlockState();
        String text = String.valueOf(be.value());
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-90F * state.getValue(PoleMountedBlock.FACING).get2DDataValue())); // same turn as the blockstate model
        pose.translate(0F, ((PoleSignBlock) state.getBlock()).kind.textY,
                -0.41F - (state.getValue(PoleMountedBlock.ON_POLE) ? PoleMountedBlock.POLE_GAP / 16F : 0F)); // just in front of the 1.4 px thick panel
        pose.scale(SCALE, -SCALE, SCALE);
        font.drawInBatch(text, -font.width(text) / 2F, -font.lineHeight / 2F, 0xFF000000, false, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }
}
