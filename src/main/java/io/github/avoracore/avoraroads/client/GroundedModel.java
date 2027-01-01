// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.block.DecoBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Adapts a road part to the block below: lowers it onto thin surfaces and, with {@code collar}, gives its
 * concrete collar the top texture of that block. With {@code stretch} only its foot goes down, because more may stand on top of it (masts, rails). Part of the chunk mesh, nothing is drawn per frame.
 */
public class GroundedModel implements DynamicBlockStateModel {
    private static final Identifier COLLAR = Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "block/rough_concrete");

    /** Overlapping parts of a post start at slightly different heights. */
    private static final float FOOT = 0.01F;

    private final BlockStateModel base;
    private final boolean collar;
    private final boolean stretch;

    private GroundedModel(BlockStateModel base, boolean collar, boolean stretch) {
        this.base = base;
        this.collar = collar;
        this.stretch = stretch;
    }

    private @Nullable BlockFace ground(BlockAndTintGetter level, BlockPos pos) {
        return collar ? BlockFace.top(level, pos.below(), level.getBlockState(pos.below())) : null;
    }

    private record GeometryKey(Object base, @Nullable BlockFace ground, float drop, GroundedModel model) {}

    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        Object baseKey = base.createGeometryKey(level, pos, state, random);
        return baseKey == null ? null : new GeometryKey(baseKey, ground(level, pos), DecoBlock.drop(level, pos), this);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        float drop = DecoBlock.drop(level, pos);
        BlockFace ground = ground(level, pos);
        if (drop == 0 && ground == null) {
            base.collectParts(level, pos, state, random, parts);
            return;
        }
        List<BlockStateModelPart> original = new ArrayList<>();
        base.collectParts(level, pos, state, random, original);
        for (BlockStateModelPart part : original) {
            List<BakedQuad> quads = new ArrayList<>();
            part.getQuads(null).forEach(q -> quads.add(adapt(q, drop, ground)));
            for (Direction d : Direction.values()) {
                part.getQuads(d).forEach(q -> quads.add(adapt(q, drop, ground)));
            }
            parts.add(new Part(quads, part));
        }
    }

    private BakedQuad adapt(BakedQuad q, float drop, @Nullable BlockFace ground) {
        TextureAtlasSprite from = q.materialInfo().sprite();
        boolean paved = ground != null && from.contents().name().equals(COLLAR);
        Vector3f[] p = new Vector3f[4];
        long[] uv = new long[4];
        for (int v = 0; v < 4; v++) {
            Vector3fc at = q.position(v);
            p[v] = new Vector3f(at.x(), stretch && at.y() > FOOT ? at.y() : at.y() - drop, at.z());
            uv[v] = q.packedUV(v);
            if (paved) {
                TextureAtlasSprite to = ground.sprite();
                // The top continues the pattern of the ground whichever way the part faces.
                boolean up = q.direction() == Direction.UP;
                float u = up ? at.x() : (UVPair.unpackU(uv[v]) - from.getU0()) / (from.getU1() - from.getU0());
                float w = up ? at.z() : (UVPair.unpackV(uv[v]) - from.getV0()) / (from.getV1() - from.getV0());
                uv[v] = UVPair.pack(to.getU(u), to.getV(w));
            }
        }
        return new BakedQuad(p[0], p[1], p[2], p[3], uv[0], uv[1], uv[2], uv[3], q.direction(), paved ? ground.material() : q.materialInfo(), q.bakedNormals(),
                paved ? BakedColors.of(ground.tint()) : q.bakedColors());
    }

    @Override
    public Material.Baked particleMaterial() {
        return base.particleMaterial();
    }

    @Override
    @BakedQuad.MaterialFlags
    public int materialFlags() {
        return base.materialFlags();
    }

    private record Part(List<BakedQuad> quads, BlockStateModelPart original) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? quads : List.of();
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return original.useAmbientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return original.particleMaterial();
        }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags() {
            return original.materialFlags();
        }
    }

    public record Unbaked(BlockStateModel.Unbaked base, boolean collar, boolean stretch) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BlockStateModel.Unbaked.CODEC.fieldOf("base").forGetter(Unbaked::base),
                Codec.BOOL.fieldOf("collar").forGetter(Unbaked::collar),
                Codec.BOOL.optionalFieldOf("stretch", false).forGetter(Unbaked::stretch)).apply(i, Unbaked::new));

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new GroundedModel(base.bake(baker), collar, stretch);
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            base.resolveDependencies(resolver);
        }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return MAP_CODEC;
        }
    }
}
