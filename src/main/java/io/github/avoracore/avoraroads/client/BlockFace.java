// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Texture and tint one side of a block shows at a position. */
record BlockFace(TextureAtlasSprite sprite, int tint) {
    /** All layers of that side, lowest first (grass blocks have two); empty for see-through or sideless blocks. */
    static List<BlockFace> of(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side) {
        Minecraft mc = Minecraft.getInstance();
        List<BlockFace> faces = new ArrayList<>();
        // Fixed seed: the same block always gives the same face, as the geometry keys of the callers promise.
        for (BlockModelPart part : mc.getBlockRenderer().getBlockModel(state).collectParts(level, pos, state, RandomSource.create(42))) {
            if (part.getRenderType(state) == ChunkSectionLayer.TRANSLUCENT) {
                continue;
            }
            for (Direction cull : new Direction[] {side, null}) {
                for (BakedQuad q : part.getQuads(cull)) {
                    if (q.direction() == side && faces.stream().noneMatch(f -> f.sprite() == q.sprite())) {
                        // The colour is baked in, so the quad itself is untinted and lit like its new owner.
                        faces.add(new BlockFace(q.sprite(), q.isTinted() ? mc.getBlockColors().getColor(state, level, pos, q.tintIndex()) | 0xFF000000 : -1));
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
