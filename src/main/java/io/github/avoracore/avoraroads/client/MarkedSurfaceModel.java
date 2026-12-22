// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.blaze3d.platform.Transparency;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import io.github.avoracore.avoraroads.marking.Marking;
import io.github.avoracore.avoraroads.marking.MarkingBlockEntity;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.geom.builders.UVPair;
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
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The normal surface model plus one marking quad on top, read from the block entity's model data.
 * Everything ends up in the chunk mesh: no per-frame rendering.
 */
public class MarkedSurfaceModel implements DynamicBlockStateModel {
    /** Texture corners (u, v) for the vertices NW, SW, SE, NE of an UP face. */
    private static final float[][] CORNERS = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};

    private final BlockStateModel base;
    private final float y;
    private final Map<Marking.Pattern, Material.Baked[]> sprites; // by Marking.Piece, one entry for plain patterns

    private MarkedSurfaceModel(BlockStateModel base, int height, Map<Marking.Pattern, Material.Baked[]> sprites) {
        this.base = base;
        // A hair above the top face so the overlay never z-fights with it.
        this.y = height / 16F + 0.0005F;
        this.sprites = sprites;
    }

    private static @Nullable Marking marking(BlockAndTintGetter level, BlockPos pos) {
        return level.getModelData(pos).get(MarkingBlockEntity.MARKING);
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
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        Object baseKey = base.createGeometryKey(level, pos, state, random);
        Marking m = marking(level, pos);
        return baseKey == null ? null : new GeometryKey(baseKey, m, neighbours(level, pos, m), this);
    }

    private record GeometryKey(Object base, @Nullable Marking marking, int neighbours, MarkedSurfaceModel model) {}

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        base.collectParts(level, pos, state, random, parts);
        Marking m = marking(level, pos);
        if (m != null) {
            Marking.Joint joint = m.pattern().connects() ? Marking.Joint.of(neighbours(level, pos, m), m.rotation()) : new Marking.Joint(Marking.Piece.CROSS, m.rotation());
            parts.add(new MarkingPart(quad(sprites.get(m.pattern())[joint.piece().ordinal()], joint.rotation(), m.color().argb), base.particleMaterial()));
        }
    }

    /** One UP quad; rotation shifts which texture corner sits on which vertex (clockwise). */
    private BakedQuad quad(Material.Baked material, int rotation, int argb) {
        TextureAtlasSprite sprite = material.sprite();
        long[] uv = new long[4];
        for (int v = 0; v < 4; v++) {
            float[] c = CORNERS[(v + rotation) & 3];
            uv[v] = UVPair.pack(sprite.getU(c[0]), sprite.getV(c[1]));
        }
        return new BakedQuad(
                new Vector3f(0, y, 0), new Vector3f(0, y, 1), new Vector3f(1, y, 1), new Vector3f(1, y, 0),
                uv[0], uv[1], uv[2], uv[3], Direction.UP,
                BakedQuad.MaterialInfo.of(material, Transparency.TRANSPARENT, -1, true, 0, true),
                BakedNormals.UNSPECIFIED, BakedColors.of(argb));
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

    private record MarkingPart(BakedQuad quad, Material.Baked particle) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? List.of(quad) : List.of();
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return true;
        }

        @Override
        public Material.Baked particleMaterial() {
            return particle;
        }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags() {
            return 0;
        }
    }

    /** Not shared through {@code baker.compute}: bake already runs inside that cache, and a nested update of it can fail. */
    private static final Function<ModelBaker, Map<Marking.Pattern, Material.Baked[]>> SPRITES = baker -> {
        Map<Marking.Pattern, Material.Baked[]> map = new EnumMap<>(Marking.Pattern.class);
        for (Marking.Pattern p : Marking.Pattern.values()) {
            Material.Baked[] pieces = new Material.Baked[p.connects() ? Marking.Piece.values().length : 1];
            for (int i = 0; i < pieces.length; i++) {
                Identifier id = Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "block/marking/" + p.id + Marking.Piece.values()[i].suffix + "_white");
                pieces[i] = baker.materials().get(new Material(id), () -> "avoraroads marking " + id);
            }
            map.put(p, pieces);
        }
        return map;
    };

    public record Unbaked(BlockStateModel.Unbaked base, int height) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BlockStateModel.Unbaked.CODEC.fieldOf("base").forGetter(Unbaked::base),
                Codec.intRange(1, LayeredBlock.MAX_HEIGHT).fieldOf("height").forGetter(Unbaked::height)).apply(i, Unbaked::new));

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new MarkedSurfaceModel(base.bake(baker), height, SPRITES.apply(baker));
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
