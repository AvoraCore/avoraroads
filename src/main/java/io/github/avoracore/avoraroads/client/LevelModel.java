// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/** A block model that changes with its surroundings; what it needs is collected into the model data before meshing. */
abstract class LevelModel extends BakedModelWrapper<BakedModel> {
    protected final BakedModel base;

    LevelModel(BakedModel base) {
        super(base);
        this.base = base;
    }

    /** Adds everything the quads depend on. */
    protected abstract ModelData collect(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data);

    protected abstract List<BakedQuad> quads(BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer);

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return collect(level, pos, state, base.getModelData(level, pos, state, data));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
        return state == null ? base.getQuads(null, side, random, data, layer) : quads(state, side, random, data, layer);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return ChunkRenderTypeSet.union(base.getRenderTypes(state, random, data), ChunkRenderTypeSet.of(RenderType.cutout()));
    }

    protected boolean inBase(BlockState state, RandomSource random, ModelData data, @Nullable RenderType layer) {
        return layer == null || base.getRenderTypes(state, random, data).contains(layer);
    }

    protected static boolean cutout(@Nullable RenderType layer) {
        return layer == null || layer == RenderType.cutout();
    }
}
