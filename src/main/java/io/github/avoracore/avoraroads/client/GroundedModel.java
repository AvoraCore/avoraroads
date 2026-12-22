// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.block.DecoBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * Adapts a road part to the block below: lowers it onto thin surfaces and, with {@code collar}, gives its
 * concrete collar the top texture of that block. Part of the chunk mesh, nothing is drawn per frame.
 */
class GroundedModel extends LevelModel {
    private static final ResourceLocation COLLAR = ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, "block/rough_concrete");

    private record Ground(@Nullable BlockFace face, float drop) {}

    private static final ModelProperty<Ground> GROUND = new ModelProperty<>();
    private final boolean collar;

    GroundedModel(BakedModel base, boolean collar) {
        super(base);
        this.collar = collar;
    }

    @Override
    protected ModelData collect(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        BlockFace face = collar ? BlockFace.top(level, pos.below(), level.getBlockState(pos.below())) : null;
        return data.derive().with(GROUND, new Ground(face, DecoBlock.drop(level, pos))).build();
    }

    @Override
    protected List<BakedQuad> quads(BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
        if (!inBase(state, random, data, layer)) {
            return List.of();
        }
        Ground ground = data.get(GROUND);
        if (ground == null || ground.drop() == 0 && ground.face() == null) {
            return base.getQuads(state, side, random, data, layer);
        }
        List<BakedQuad> quads = new ArrayList<>();
        if (side == null) { // lowered faces no longer touch the neighbour, so none is culled
            base.getQuads(state, null, random, data, layer).forEach(q -> quads.add(adapt(q, ground.drop(), ground.face())));
            for (Direction d : Direction.values()) {
                base.getQuads(state, d, random, data, layer).forEach(q -> quads.add(adapt(q, ground.drop(), ground.face())));
            }
        }
        return quads;
    }

    private static BakedQuad adapt(BakedQuad q, float drop, @Nullable BlockFace ground) {
        TextureAtlasSprite from = q.getSprite();
        boolean paved = ground != null && from.contents().name().equals(COLLAR);
        int[] data = q.getVertices().clone();
        for (int at = 0; at < data.length; at += Quads.STRIDE) {
            float y = Float.intBitsToFloat(data[at + 1]);
            data[at + 1] = Float.floatToRawIntBits(y - drop);
            if (paved) {
                TextureAtlasSprite to = ground.sprite();
                // The top continues the pattern of the ground whichever way the part faces.
                boolean up = q.getDirection() == Direction.UP;
                float u = up ? Float.intBitsToFloat(data[at]) : (Float.intBitsToFloat(data[at + Quads.U]) - from.getU0()) / (from.getU1() - from.getU0());
                float w = up ? Float.intBitsToFloat(data[at + 2]) : (Float.intBitsToFloat(data[at + Quads.U + 1]) - from.getV0()) / (from.getV1() - from.getV0());
                data[at + Quads.U] = Float.floatToRawIntBits(to.getU(u));
                data[at + Quads.U + 1] = Float.floatToRawIntBits(to.getV(w));
                data[at + Quads.COLOR] = Quads.abgr(ground.tint());
            }
        }
        return new BakedQuad(data, paved ? -1 : q.getTintIndex(), q.getDirection(), paved ? ground.sprite() : from, q.isShade(), q.getLightEmission(), q.hasAmbientOcclusion());
    }
}
