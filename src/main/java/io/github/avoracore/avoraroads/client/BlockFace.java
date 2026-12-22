// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Texture and tint colour of one side of another block, for models that borrow its look. */
record BlockFace(TextureAtlasSprite sprite, int tint) {
    /** All layers of that side, lowest first (grass blocks have two); empty for see-through or sideless blocks. */
    static List<BlockFace> of(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side) {
        Minecraft mc = Minecraft.getInstance();
        List<BlockFace> faces = new ArrayList<>();
        List<BlockStateModelPart> parts = new ArrayList<>();
        // Fixed seed: the same block always gives the same face, as the geometry keys of the callers promise.
        mc.getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(42), parts);
        for (BlockStateModelPart part : parts) {
            for (Direction cull : new Direction[] {side, null}) {
                for (BakedQuad q : part.getQuads(cull)) {
                    BakedQuad.MaterialInfo m = q.materialInfo();
                    if (q.direction() == side && m.layer() != ChunkSectionLayer.TRANSLUCENT && faces.stream().noneMatch(f -> f.sprite() == m.sprite())) {
                        BlockTintSource tint = m.tintIndex() < 0 ? null : mc.getBlockColors().getTintSource(state, m.tintIndex());
                        faces.add(new BlockFace(m.sprite(), tint == null ? -1 : tint.colorInWorld(state, level, pos) | 0xFF000000));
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
}
