// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.avoracore.avoraroads.traffic.PoleMountedBlock;
import io.github.avoracore.avoraroads.traffic.PoleSignBlock;
import io.github.avoracore.avoraroads.traffic.PoleSignBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Draws the number of a speed limit or route sign on its front face. */
public class PoleSignRenderer implements BlockEntityRenderer<PoleSignBlockEntity, PoleSignRenderer.State> {
    /** Text scale: 3 characters span about half a block. */
    private static final float SCALE = 0.65F / 24F;
    private final Font font;

    public PoleSignRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    public static class State extends BlockEntityRenderState {
        FormattedCharSequence text = FormattedCharSequence.EMPTY;
        int turns;
        boolean onPole;
        float textY;
    }

    /** Vanilla stops at 64 blocks, where the sign itself is still visible. */
    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PoleSignBlockEntity be, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, camera, breakProgress);
        state.text = Component.literal(String.valueOf(be.value())).getVisualOrderText();
        state.turns = be.getBlockState().getValue(PoleMountedBlock.FACING).get2DDataValue();
        state.onPole = be.getBlockState().getValue(PoleMountedBlock.ON_POLE);
        state.textY = ((PoleSignBlock) be.getBlockState().getBlock()).kind.textY;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-90F * state.turns)); // same turn as the blockstate model
        pose.translate(0F, state.textY, -0.41F - (state.onPole ? PoleMountedBlock.POLE_GAP / 16F : 0F)); // just in front of the 1.4 px thick panel
        pose.scale(SCALE, -SCALE, SCALE);
        out.submitText(pose, -font.width(state.text) / 2F, -font.lineHeight / 2F, state.text, false,
                Font.DisplayMode.POLYGON_OFFSET, state.lightCoords, 0xFF000000, 0, 0);
        pose.popPose();
    }
}
