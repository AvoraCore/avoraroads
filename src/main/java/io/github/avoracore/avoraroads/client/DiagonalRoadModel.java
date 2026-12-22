// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.block.DiagonalRoadBlock;
import io.github.avoracore.avoraroads.block.DiagonalRoadBlockEntity;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;

/**
 * Two triangular prisms built from the halves stored in the block entity. Built in north frame
 * (left half = south-west triangle, right half = north-east triangle), then turned to {@code facing}.
 */
class DiagonalRoadModel extends LevelModel {
    DiagonalRoadModel(BlockStateModel base) {
        super(base);
    }

    /** One half with the textures of its block. */
    private record Look(int height, List<BlockFace> top, List<BlockFace> side) {
        static Look of(BlockAndTintGetter level, BlockPos pos, DiagonalRoadBlockEntity.Half half) {
            List<BlockFace> top = BlockFace.of(level, pos, half.block(), Direction.UP);
            List<BlockFace> side = BlockFace.of(level, pos, half.block(), Direction.NORTH);
            return new Look(half.height(), top, side.isEmpty() ? top : side);
        }
    }

    private record Looks(Look left, Look right) {}

    @Override
    protected Looks look(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        DiagonalRoadBlockEntity.Halves h = level.getBlockEntityRenderData(pos) instanceof DiagonalRoadBlockEntity.Halves saved ? saved
                : new DiagonalRoadBlockEntity.Halves(DiagonalRoadBlockEntity.Half.asphalt(), DiagonalRoadBlockEntity.Half.asphalt());
        return new Looks(Look.of(level, pos, h.left()), Look.of(level, pos, h.right()));
    }

    @Override
    protected void emit(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, Base base, Predicate<@Nullable Direction> cull) {
        Looks looks = look(level, pos, state);
        int turns = RoadSurfaceBlock.rotationFor(state.getValue(DiagonalRoadBlock.FACING));
        // Corners in north frame: NW(0,0) SW(0,1) SE(1,1) NE(1,0) as (x, z).
        prism(out, looks.left(), new float[][] {{0, 0}, {0, 1}, {1, 1}}, turns);
        prism(out, looks.right(), new float[][] {{0, 0}, {1, 1}, {1, 0}}, turns);
    }

    /** Triangle given counter-clockwise seen from above; walls on every triangle edge. */
    private static void prism(QuadEmitter out, Look half, float[][] tri, int turns) {
        float y = half.height() / 16F;
        float[][] t = new float[3][];
        for (int i = 0; i < 3; i++) {
            t[i] = turn(tri[i], turns);
        }
        for (BlockFace face : half.top()) {
            Quads.emit(out, face, Direction.UP, null, new float[][] {{t[0][0], y, t[0][1]}, {t[1][0], y, t[1][1]}, {t[2][0], y, t[2][1]}, {t[2][0], y, t[2][1]}},
                    new float[][] {t[0], t[1], t[2], t[2]});
            Quads.emit(out, face, Direction.DOWN, Direction.DOWN, new float[][] {{t[0][0], 0, t[0][1]}, {t[2][0], 0, t[2][1]}, {t[1][0], 0, t[1][1]}, {t[1][0], 0, t[1][1]}},
                    new float[][] {t[0], t[2], t[1], t[1]});
        }
        for (int i = 0; i < 3; i++) {
            // Walking the triangle in this order the outside is on the right; vertex order as vanilla side faces.
            float[] a = t[i];
            float[] b = t[(i + 1) % 3];
            Direction outward = Direction.getApproximateNearest(-(b[1] - a[1]), 0, b[0] - a[0]);
            for (BlockFace face : half.side()) {
                Quads.emit(out, face, outward, null, new float[][] {{a[0], y, a[1]}, {a[0], 0, a[1]}, {b[0], 0, b[1]}, {b[0], y, b[1]}},
                        new float[][] {{0, 0}, {0, y}, {1, y}, {1, 0}});
            }
        }
    }

    /** Quarter turns clockwise seen from above around the block centre. */
    private static float[] turn(float[] xz, int turns) {
        float x = xz[0];
        float z = xz[1];
        for (int i = 0; i < turns; i++) {
            float nx = 1 - z;
            z = x;
            x = nx;
        }
        return new float[] {x, z};
    }
}
