// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.RoadPart;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import io.github.avoracore.avoraroads.marking.Marking;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Puts the models that look at their surroundings around the plain ones after baking. */
final class BlockModels {
    private BlockModels() {}

    static BakedModel wrap(BlockState state, BakedModel model, Function<Material, TextureAtlasSprite> textures) {
        Block block = state.getBlock();
        if (block instanceof RoadSurfaceBlock && state.getValue(RoadSurfaceBlock.MARKED)) {
            BiFunction<Marking.Pattern, Marking.Piece, TextureAtlasSprite> sprites = (pattern, piece) -> textures.apply(new Material(TextureAtlas.LOCATION_BLOCKS,
                    ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, "block/marking/" + pattern.id + piece.suffix + "_white")));
            return new MarkedSurfaceModel(model, state, sprites);
        }
        if (block == ModRegistry.DIAGONAL_ROAD.get()) {
            return new DiagonalRoadModel(model);
        }
        if (block.hasDynamicShape()) {
            boolean collar = List.of(RoadPart.MANHOLE, RoadPart.STORM_DRAIN, RoadPart.CHANNEL_DRAIN).stream().anyMatch(p -> ModRegistry.PARTS.get(p).get() == block);
            return new GroundedModel(model, collar);
        }
        return model;
    }
}
