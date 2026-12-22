// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.RoadPart;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Puts the models that look at their surroundings around the plain ones after baking. */
final class BlockModels {
    private BlockModels() {}

    static BlockStateModel wrap(BlockState state, BlockStateModel model, Function<ResourceLocation, TextureAtlasSprite> sprites) {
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
        return model;
    }

    private static ResourceLocation id(String texture) {
        return ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, "block/" + texture);
    }
}
