// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Texture and tint colour of one side of another block, for models that borrow its look. */
record BlockFace(BakedQuad.MaterialInfo material, int tint) {
    /** All layers of that side, lowest first (grass blocks have two); empty for see-through or sideless blocks. */
    static List<BlockFace> of(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side) {
        return of(level, level, pos, state, side);
    }

    /** The plain look of {@code state}, whatever stands at {@code pos}; only biome colours come from there. */
    static @Nullable BlockFace plainTop(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        List<BlockFace> faces = of(BlockAndTintGetter.EMPTY, level, pos, state, Direction.UP);
        return faces.isEmpty() ? null : faces.getFirst();
    }

    private static List<BlockFace> of(BlockAndTintGetter around, BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        // Fixed seed: the same block always gives the same face, as the geometry keys of the callers promise.
        Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).collectParts(around, pos, state, RandomSource.create(42), parts);
        List<BlockFace> faces = new ArrayList<>();
        for (BlockStateModelPart part : parts) {
            for (Direction cull : new Direction[] {side, null}) {
                for (BakedQuad q : part.getQuads(cull)) {
                    BakedQuad.MaterialInfo m = q.materialInfo();
                    if (q.direction() == side && m.layer() != ChunkSectionLayer.TRANSLUCENT && faces.stream().noneMatch(f -> f.sprite() == m.sprite())) {
                        BlockTintSource tint = m.tintIndex() < 0 ? null : Minecraft.getInstance().getBlockColors().getTintSource(state, m.tintIndex());
                        // The colour is baked in, so the quad itself is untinted and lit like its new owner.
                        faces.add(new BlockFace(new BakedQuad.MaterialInfo(m.sprite(), m.layer(), m.itemRenderType(), m.itemGlintRenderType(),
                                m.itemGlintSpecialRenderType(), -1, null, 0, true), tint == null ? -1 : tint.colorInWorld(state, level, pos) | 0xFF000000));
                    }
                }
            }
        }
        return faces;
    }

    static @Nullable BlockFace top(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        List<BlockFace> faces = of(level, pos, state, Direction.UP);
        return faces.isEmpty() ? null : faces.getFirst();
    }

    TextureAtlasSprite sprite() {
        return material.sprite();
    }
}
