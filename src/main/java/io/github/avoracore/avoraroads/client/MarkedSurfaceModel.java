// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import io.github.avoracore.avoraroads.marking.Marking;
import io.github.avoracore.avoraroads.marking.MarkingBlockEntity;
import java.util.function.BiFunction;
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
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * The normal surface model plus one marking quad on top, read from the block entity's model data.
 * Everything ends up in the chunk mesh: no per-frame rendering.
 */
class MarkedSurfaceModel extends LevelModel {
    /** Texture corners (u, v) for the vertices NW, SW, SE, NE of an UP face. */
    private static final float[][] CORNERS = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};

    private record Painted(Marking marking, int neighbours) {}

    private static final ModelProperty<Painted> PAINTED = new ModelProperty<>();
    private final float y;
    private final BiFunction<Marking.Pattern, Marking.Piece, TextureAtlasSprite> sprites;

    MarkedSurfaceModel(BakedModel base, BlockState state, BiFunction<Marking.Pattern, Marking.Piece, TextureAtlasSprite> sprites) {
        super(base);
        // A hair above the top face so the overlay never z-fights with it.
        this.y = state.getValue(LayeredBlock.HEIGHT) / 16F + 0.0005F;
        this.sprites = sprites;
    }

    private static @Nullable Marking marking(BlockAndTintGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MarkingBlockEntity be ? be.getMarking() : null;
    }

    /** Neighbour bits (see {@link Marking.Piece}) of a connecting line, 0 for every other pattern. */
    private static int neighbours(BlockAndTintGetter level, BlockPos pos, @Nullable Marking m) {
        int bits = 0;
        if (m != null && m.pattern().connects()) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                Marking other = marking(level, pos.relative(d));
                if (other != null && other.pattern() == m.pattern() && other.color() == m.color()) {
                    bits |= 1 << RoadSurfaceBlock.rotationFor(d);
                }
            }
        }
        return bits;
    }

    @Override
    protected ModelData collect(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        Marking m = data.get(MarkingBlockEntity.MARKING);
        return m == null ? data : data.derive().with(PAINTED, new Painted(m, neighbours(level, pos, m))).build();
    }

    @Override
    protected List<BakedQuad> quads(BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
        List<BakedQuad> quads = inBase(state, random, data, layer) ? base.getQuads(state, side, random, data, layer) : List.of();
        Painted p = data.get(PAINTED);
        if (side != null || p == null || !cutout(layer)) {
            return quads;
        }
        Marking m = p.marking();
        Marking.Joint joint = m.pattern().connects() ? Marking.Joint.of(p.neighbours(), m.rotation()) : new Marking.Joint(Marking.Piece.CROSS, m.rotation());
        Marking.Piece piece = m.pattern().connects() ? joint.piece() : Marking.Piece.values()[0];
        List<BakedQuad> all = new ArrayList<>(quads);
        all.add(quad(sprites.apply(m.pattern(), piece), joint.rotation(), m.color().argb));
        return all;
    }

    /** One UP quad; rotation shifts which texture corner sits on which vertex (clockwise). */
    private BakedQuad quad(TextureAtlasSprite sprite, int rotation, int argb) {
        float[][] uv = new float[4][];
        for (int v = 0; v < 4; v++) {
            uv[v] = CORNERS[(v + rotation) & 3];
        }
        return Quads.of(sprite, argb, Direction.UP, new float[][] {{0, y, 0}, {0, y, 1}, {1, y, 1}, {1, y, 0}}, uv);
    }
}
