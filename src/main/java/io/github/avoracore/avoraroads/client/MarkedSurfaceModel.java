// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import io.github.avoracore.avoraroads.marking.Marking;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;

/** The normal surface model plus one marking quad on top, read from the block entity's render data. */
class MarkedSurfaceModel extends LevelModel {
    /** Texture corners (u, v) for the vertices NW, SW, SE, NE of an UP face. */
    private static final float[][] CORNERS = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};

    private record Painted(@Nullable Marking marking, int neighbours) {}

    private final float y;
    private final BiFunction<Marking.Pattern, Marking.Piece, TextureAtlasSprite> sprites;

    MarkedSurfaceModel(BlockStateModel base, BlockState state, BiFunction<Marking.Pattern, Marking.Piece, TextureAtlasSprite> sprites) {
        super(base);
        // A hair above the top face so the overlay never z-fights with it.
        this.y = state.getValue(LayeredBlock.HEIGHT) / 16F + 0.0005F;
        this.sprites = sprites;
    }

    private static @Nullable Marking marking(BlockAndTintGetter level, BlockPos pos) {
        return level.getBlockEntityRenderData(pos) instanceof Marking m ? m : null;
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
    protected Painted look(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        Marking m = marking(level, pos);
        return new Painted(m, neighbours(level, pos, m));
    }

    @Override
    protected void emit(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, Base base, Predicate<@Nullable Direction> cull) {
        base.emit(cull);
        Painted p = look(level, pos, state);
        Marking m = p.marking();
        if (m == null) {
            return;
        }
        Marking.Joint joint = m.pattern().connects() ? Marking.Joint.of(p.neighbours(), m.rotation()) : new Marking.Joint(Marking.Piece.CROSS, m.rotation());
        float[][] uv = new float[4][];
        for (int v = 0; v < 4; v++) {
            uv[v] = CORNERS[(v + joint.rotation()) & 3]; // rotation shifts which texture corner sits on which vertex (clockwise)
        }
        TextureAtlasSprite sprite = sprites.apply(m.pattern(), m.pattern().connects() ? joint.piece() : Marking.Piece.values()[0]);
        Quads.emit(out, new BlockFace(sprite, m.color().argb), Direction.UP, null, new float[][] {{0, y, 0}, {0, y, 1}, {1, y, 1}, {1, y, 0}}, uv);
    }
}
