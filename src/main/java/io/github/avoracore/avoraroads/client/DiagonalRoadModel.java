// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.serialization.MapCodec;
import io.github.avoracore.avoraroads.block.DiagonalRoadBlock;
import io.github.avoracore.avoraroads.block.DiagonalRoadBlockEntity;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import io.github.avoracore.avoraroads.block.Surface;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Two triangular prisms built from the halves stored in the block entity. Built in north frame
 * (left half = south-west triangle, right half = north-east triangle), then turned to {@code facing}.
 */
public class DiagonalRoadModel implements DynamicBlockStateModel {
    private final TextureAtlasSprite particle;

    private DiagonalRoadModel(TextureAtlasSprite particle) {
        this.particle = particle;
    }

    /** One half with the textures of its block. */
    private record Look(int height, List<BlockFace> top, List<BlockFace> side) {
        static Look of(BlockAndTintGetter level, BlockPos pos, DiagonalRoadBlockEntity.Half half) {
            List<BlockFace> top = BlockFace.of(level, pos, half.block(), Direction.UP);
            List<BlockFace> side = BlockFace.of(level, pos, half.block(), Direction.NORTH);
            return new Look(half.height(), top, side.isEmpty() ? top : side);
        }
    }

    private static DiagonalRoadBlockEntity.Halves halves(BlockAndTintGetter level, BlockPos pos) {
        DiagonalRoadBlockEntity.Halves h = level.getModelData(pos).get(DiagonalRoadBlockEntity.HALVES);
        return h != null ? h : new DiagonalRoadBlockEntity.Halves(DiagonalRoadBlockEntity.Half.asphalt(), DiagonalRoadBlockEntity.Half.asphalt());
    }

    private static Direction facing(BlockState state) {
        return state.hasProperty(DiagonalRoadBlock.FACING) ? state.getValue(DiagonalRoadBlock.FACING) : Direction.NORTH;
    }

    @Override
    public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        DiagonalRoadBlockEntity.Halves h = halves(level, pos);
        return new GeometryKey(Look.of(level, pos, h.left()), Look.of(level, pos, h.right()), facing(state), this);
    }

    private record GeometryKey(Look left, Look right, Direction facing, DiagonalRoadModel model) {}

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockModelPart> parts) {
        DiagonalRoadBlockEntity.Halves h = halves(level, pos);
        int turns = RoadSurfaceBlock.rotationFor(facing(state));
        List<BakedQuad> quads = new ArrayList<>();
        List<BakedQuad> down = new ArrayList<>();
        // Corners in north frame: NW(0,0) SW(0,1) SE(1,1) NE(1,0) as (x, z).
        prism(Look.of(level, pos, h.left()), new float[][] {{0, 0}, {0, 1}, {1, 1}}, turns, quads, down);
        prism(Look.of(level, pos, h.right()), new float[][] {{0, 0}, {1, 1}, {1, 0}}, turns, quads, down);
        parts.add(new Part(quads, down, particleIcon()));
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
        var s = face.sprite();
        return new BakedQuad(
                new Vector3f(p0[0], p0[1], p0[2]), new Vector3f(p1[0], p1[1], p1[2]), new Vector3f(p2[0], p2[1], p2[2]), new Vector3f(p3[0], p3[1], p3[2]),
                UVPair.pack(s.getU(uv0[0]), s.getV(uv0[1])), UVPair.pack(s.getU(uv1[0]), s.getV(uv1[1])),
                UVPair.pack(s.getU(uv2[0]), s.getV(uv2[1])), UVPair.pack(s.getU(uv3[0]), s.getV(uv3[1])),
                -1, dir, s, true, 0, BakedNormals.UNSPECIFIED, BakedColors.of(face.tint()), true);
    }

    @Override
    public TextureAtlasSprite particleIcon() {
        return particle;
    }


    private record Part(List<BakedQuad> quads, List<BakedQuad> down, TextureAtlasSprite particle) implements BlockModelPart {
        @Override
        public ChunkSectionLayer getRenderType(BlockState state) {
            return ChunkSectionLayer.CUTOUT;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? quads : direction == Direction.DOWN ? down : List.of();
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return true;
        }

        @Override
        public TextureAtlasSprite particleIcon() {
            return particle;
        }
    }

    public record Unbaked() implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new DiagonalRoadModel(baker.sprites().get(new Material(TextureAtlas.LOCATION_BLOCKS, Identifier.parse(Surface.ASPHALT.topTexture())), () -> "avoraroads diagonal"));
        }

        @Override
        public void resolveDependencies(Resolver resolver) {}

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return MAP_CODEC;
        }
    }
}
