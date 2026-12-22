// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.block.DecoBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import org.jetbrains.annotations.Nullable;

/**
 * Adapts a road part to the block below: lowers it onto thin surfaces and, with {@code collar}, gives its
 * concrete collar the top texture of that block. Part of the chunk mesh, nothing is drawn per frame.
 */
public class GroundedModel implements DynamicBlockStateModel {
    private static final ResourceLocation COLLAR = ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, "block/rough_concrete");

    private final BlockStateModel base;
    private final boolean collar;

    private GroundedModel(BlockStateModel base, boolean collar) {
        this.base = base;
        this.collar = collar;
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
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockModelPart> parts) {
        float drop = DecoBlock.drop(level, pos);
        BlockFace ground = ground(level, pos);
        if (drop == 0 && ground == null) {
            base.collectParts(level, pos, state, random, parts);
            return;
        }
        List<BlockModelPart> original = new ArrayList<>();
        base.collectParts(level, pos, state, random, original);
        for (BlockModelPart part : original) {
            List<BakedQuad> quads = new ArrayList<>();
            part.getQuads(null).forEach(q -> quads.add(adapt(q, drop, ground)));
            for (Direction d : Direction.values()) {
                part.getQuads(d).forEach(q -> quads.add(adapt(q, drop, ground)));
            }
            parts.add(new Part(quads, part));
        }
    }

    private static BakedQuad adapt(BakedQuad q, float drop, @Nullable BlockFace ground) {
        TextureAtlasSprite from = q.sprite();
        boolean paved = ground != null && from.contents().name().equals(COLLAR);
        int[] data = q.vertices().clone();
        for (int at = 0; at < data.length; at += Quads.STRIDE) {
            float y = Float.intBitsToFloat(data[at + 1]);
            data[at + 1] = Float.floatToRawIntBits(y - drop);
            if (paved) {
                TextureAtlasSprite to = ground.sprite();
                // The top continues the pattern of the ground whichever way the part faces.
                boolean up = q.direction() == Direction.UP;
                float u = up ? Float.intBitsToFloat(data[at]) : (Float.intBitsToFloat(data[at + Quads.U]) - from.getU0()) / (from.getU1() - from.getU0());
                float w = up ? Float.intBitsToFloat(data[at + 2]) : (Float.intBitsToFloat(data[at + Quads.U + 1]) - from.getV0()) / (from.getV1() - from.getV0());
                data[at + Quads.U] = Float.floatToRawIntBits(to.getU(u));
                data[at + Quads.U + 1] = Float.floatToRawIntBits(to.getV(w));
                data[at + Quads.COLOR] = Quads.abgr(ground.tint());
            }
        }
        return new BakedQuad(data, paved ? -1 : q.tintIndex(), q.direction(), paved ? ground.sprite() : from, q.shade(), q.lightEmission(), q.hasAmbientOcclusion());
    }

    @Override
    public TextureAtlasSprite particleIcon() {
        return base.particleIcon();
    }


    private record Part(List<BakedQuad> quads, BlockModelPart original) implements BlockModelPart {
        @Override
        public ChunkSectionLayer getRenderType(BlockState state) {
            return original.getRenderType(state);
        }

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
        public TextureAtlasSprite particleIcon() {
            return original.particleIcon();
        }
    }

    public record Unbaked(BlockStateModel.Unbaked base, boolean collar) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BlockStateModel.Unbaked.CODEC.fieldOf("base").forGetter(Unbaked::base),
                Codec.BOOL.fieldOf("collar").forGetter(Unbaked::collar)).apply(i, Unbaked::new));

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new GroundedModel(base.bake(baker), collar);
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
