// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.RoadPart;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import org.jetbrains.annotations.Nullable;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Puts the models that look at their surroundings around the plain ones after baking. */
final class BlockModels {
    private BlockModels() {}

    static BakedModel wrap(BlockState state, BakedModel model, Function<ResourceLocation, TextureAtlasSprite> sprites) {
        Block block = state.getBlock();
        if (block instanceof RoadSurfaceBlock && state.getValue(RoadSurfaceBlock.MARKED)) {
            return new MarkedSurfaceModel(model, state, (pattern, piece) -> sprites.apply(id("marking/" + pattern.id + piece.suffix + "_white")));
        }
        if (block == ModRegistry.DIAGONAL_ROAD.get()) {
            return new DiagonalRoadModel(model);
        }
        if (block.hasDynamicShape() && ModRegistry.DECO.stream().anyMatch(b -> b.get() == block)) {
            boolean collar = List.of(RoadPart.MANHOLE, RoadPart.STORM_DRAIN, RoadPart.CHANNEL_DRAIN).stream().anyMatch(p -> ModRegistry.PARTS.get(p).get() == block);
            return new GroundedModel(model, collar ? sprites.apply(id("rough_concrete")) : null);
        }
        return block.defaultBlockState().canOcclude() ? model : new PlainModel(model);
    }

    /** Draws the model as it is, but with the light its elements give off. */
    private static class PlainModel extends LevelModel {
        PlainModel(BakedModel base) {
            super(base);
        }

        @Override
        protected Object look(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return this;
        }

        @Override
        protected void emit(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, Base base, Predicate<@Nullable Direction> cull) {
            base.emit(cull);
        }
    }

    private static ResourceLocation id(String texture) {
        return ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, "block/" + texture);
    }
}
