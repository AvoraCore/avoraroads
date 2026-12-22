// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.block.DiagonalRoadBlock;
import io.github.avoracore.avoraroads.block.DiagonalRoadBlockEntity;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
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
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Two triangular prisms built from the halves stored in the block entity. Built in north frame
 * (left half = south-west triangle, right half = north-east triangle), then turned to {@code facing}.
 */
class DiagonalRoadModel extends LevelModel {
    private record Looks(Look left, Look right) {}

    private static final ModelProperty<Looks> LOOKS = new ModelProperty<>();

    DiagonalRoadModel(BakedModel base) {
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

    @Override
    protected ModelData collect(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        DiagonalRoadBlockEntity.Halves h = data.get(DiagonalRoadBlockEntity.HALVES);
        if (h == null) {
            h = new DiagonalRoadBlockEntity.Halves(DiagonalRoadBlockEntity.Half.asphalt(), DiagonalRoadBlockEntity.Half.asphalt());
        }
        return data.derive().with(LOOKS, new Looks(Look.of(level, pos, h.left()), Look.of(level, pos, h.right()))).build();
    }

    @Override
    protected List<BakedQuad> quads(BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
        Looks looks = data.get(LOOKS);
        if (looks == null || !cutout(layer) || side != null && side != Direction.DOWN) {
            return List.of();
        }
        int turns = RoadSurfaceBlock.rotationFor(state.getValue(DiagonalRoadBlock.FACING));
        List<BakedQuad> quads = new ArrayList<>();
        List<BakedQuad> down = new ArrayList<>();
        // Corners in north frame: NW(0,0) SW(0,1) SE(1,1) NE(1,0) as (x, z).
        prism(looks.left(), new float[][] {{0, 0}, {0, 1}, {1, 1}}, turns, quads, down);
        prism(looks.right(), new float[][] {{0, 0}, {1, 1}, {1, 0}}, turns, quads, down);
        return side == null ? quads : down;
    }

    /** Triangle given counter-clockwise seen from above; walls on every triangle edge. */
    private static void prism(Look half, float[][] tri, int turns, List<BakedQuad> quads, List<BakedQuad> down) {
        float y = half.height() / 16F;
        float[][] t = new float[3][];
        for (int i = 0; i < 3; i++) {
            t[i] = turn(tri[i], turns);
        }
        for (BlockFace face : half.top()) {
            quads.add(quad(face, Direction.UP,
                    new float[] {t[0][0], y, t[0][1]}, new float[] {t[1][0], y, t[1][1]}, new float[] {t[2][0], y, t[2][1]}, new float[] {t[2][0], y, t[2][1]},
                    flatUv(t[0]), flatUv(t[1]), flatUv(t[2]), flatUv(t[2])));
            down.add(quad(face, Direction.DOWN,
                    new float[] {t[0][0], 0, t[0][1]}, new float[] {t[2][0], 0, t[2][1]}, new float[] {t[1][0], 0, t[1][1]}, new float[] {t[1][0], 0, t[1][1]},
                    flatUv(t[0]), flatUv(t[2]), flatUv(t[1]), flatUv(t[1])));
        }
        for (int i = 0; i < 3; i++) {
            // Walking the triangle in this order the outside is on the right; vertex order as vanilla side faces.
            float[] a = t[i];
            float[] b = t[(i + 1) % 3];
            Direction outward = Direction.getApproximateNearest(-(b[1] - a[1]), 0, b[0] - a[0]);
            for (BlockFace face : half.side()) {
                quads.add(quad(face, outward,
                        new float[] {a[0], y, a[1]}, new float[] {a[0], 0, a[1]}, new float[] {b[0], 0, b[1]}, new float[] {b[0], y, b[1]},
                        new float[] {0, 0}, new float[] {0, y}, new float[] {1, y}, new float[] {1, 0}));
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

    private static float[] flatUv(float[] xz) {
        return new float[] {xz[0], xz[1]};
    }

    private static BakedQuad quad(BlockFace face, Direction dir, float[] p0, float[] p1, float[] p2, float[] p3,
            float[] uv0, float[] uv1, float[] uv2, float[] uv3) {
        return Quads.of(face.sprite(), face.tint(), dir, new float[][] {p0, p1, p2, p3}, new float[][] {uv0, uv1, uv2, uv3});
    }
}
