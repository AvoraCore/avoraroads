// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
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
import org.jetbrains.annotations.Nullable;

/** Texture and tint one side of a block shows at a position. */
record BlockFace(TextureAtlasSprite sprite, int tint) {
    /** All layers of that side, lowest first (grass blocks have two); empty for see-through or sideless blocks. */
    static List<BlockFace> of(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        ModelData data = model.getModelData(level, pos, state, ModelData.EMPTY);
        List<BlockFace> faces = new ArrayList<>();
        for (RenderType layer : model.getRenderTypes(state, RandomSource.create(42), data)) {
            if (layer == RenderType.translucent()) {
                continue;
            }
            for (Direction cull : new Direction[] {side, null}) {
                for (BakedQuad q : model.getQuads(state, cull, RandomSource.create(42), data, layer)) {
                    if (q.getDirection() == side && faces.stream().noneMatch(f -> f.sprite() == q.getSprite())) {
                        // The colour is baked in, so the quad itself is untinted and lit like its new owner.
                        faces.add(new BlockFace(q.getSprite(), q.isTinted() ? mc.getBlockColors().getColor(state, level, pos, q.getTintIndex()) | 0xFF000000 : -1));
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
