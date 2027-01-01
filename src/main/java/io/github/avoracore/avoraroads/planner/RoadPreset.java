// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.planner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.CurbBlock;
import io.github.avoracore.avoraroads.block.SidewalkBlock;
import io.github.avoracore.avoraroads.block.Surface;
import io.github.avoracore.avoraroads.marking.Marking;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;

/**
 * Cross-section of a planned road. Mutable: the planner screen edits it in place.
 * The codec limits every value, so a preset from a file or a client is always safe to build.
 */
public class RoadPreset {
    public enum DecoSide implements StringRepresentable {
        BOTH, LEFT, RIGHT, ALTERNATE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Edges in curves: whole blocks, steps of half a block, or exactly along the curve. */
    public enum Rounding implements StringRepresentable {
        OFF, SLIGHT, FULL;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final int MAX_LANES = 6;
    public static final int MIN_LANE_WIDTH = 2;
    /** Cars are 3 blocks wide: the editor offers nothing narrower for them. */
    public static final int CAR_LANE = 4;
    public static final int MAX_LANE_WIDTH = 6;
    public static final int MAX_SIDEWALK = 6;
    public static final int MIN_SPACING = 1;
    /** Delineators stand 50 m apart in Germany. */
    public static final int MAX_SPACING = 50;
    public static final int MAX_MAST = 10;
    public static final int MAX_FILL = 16;
    public static final int MAX_CLEAR = 16;
    public static final int MAX_MEDIAN = 8;
    public static final int MAX_HARD_SHOULDER = 4;
    public static final int MAX_CYCLE_PATH = 4;
    public static final int MAX_DASH = 12;
    /** One pixel per block: the steepest slope with equal, low steps. */
    public static final int MAX_GRADE = 6;
    public static final int MAX_SMOOTH = 10;

    private record Lines(Optional<Marking.RollerSettings> center, Optional<Marking.RollerSettings> lane, Optional<Marking.RollerSettings> edge) {
        static final MapCodec<Lines> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Marking.RollerSettings.CODEC.optionalFieldOf("center_line").forGetter(Lines::center),
                Marking.RollerSettings.CODEC.optionalFieldOf("lane_line").forGetter(Lines::lane),
                Marking.RollerSettings.CODEC.optionalFieldOf("edge_line").forGetter(Lines::edge)).apply(i, Lines::new));
    }

    /** Parts of the German road types. All optional, so older preset files stay valid. */
    private record Extras(int median, boolean medianRail, int hardShoulder, int cyclePath, int dash, int grade,
            int curveSmooth, int slopeSmooth, boolean fullBlocks, Rounding rounding) {
        static final MapCodec<Extras> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(0, MAX_MEDIAN).optionalFieldOf("median", 0).forGetter(Extras::median),
                Codec.BOOL.optionalFieldOf("median_rail", false).forGetter(Extras::medianRail),
                Codec.intRange(0, MAX_HARD_SHOULDER).optionalFieldOf("hard_shoulder", 0).forGetter(Extras::hardShoulder),
                Codec.intRange(0, MAX_CYCLE_PATH).optionalFieldOf("cycle_path", 0).forGetter(Extras::cyclePath),
                Codec.intRange(0, MAX_DASH).optionalFieldOf("dash", 0).forGetter(Extras::dash),
                Codec.intRange(0, 12).optionalFieldOf("max_grade", 0).forGetter(Extras::grade),
                Codec.intRange(0, MAX_SMOOTH).optionalFieldOf("curve_smooth", 1).forGetter(Extras::curveSmooth),
                Codec.intRange(0, MAX_SMOOTH).optionalFieldOf("slope_smooth", 5).forGetter(Extras::slopeSmooth),
                Codec.BOOL.optionalFieldOf("full_blocks", true).forGetter(Extras::fullBlocks),
                StringRepresentable.fromEnum(Rounding::values).optionalFieldOf("rounding", Rounding.SLIGHT).forGetter(Extras::rounding)).apply(i, Extras::new));
    }

    public static final Codec<RoadPreset> CODEC = RecordCodecBuilder.create(i -> i.group(
            StringRepresentable.fromValues(Surface::values).fieldOf("surface").forGetter(p -> p.surface),
            Codec.intRange(1, MAX_LANES).fieldOf("lanes").forGetter(p -> p.lanes),
            Codec.intRange(MIN_LANE_WIDTH, MAX_LANE_WIDTH).fieldOf("lane_width").forGetter(p -> p.laneWidth),
            Lines.CODEC.forGetter(p -> new Lines(p.centerLine, p.laneLine, p.edgeLine)),
            byId(CurbBlock.Type.values(), t -> t.id).optionalFieldOf("curb").forGetter(p -> p.curb),
            byId(SidewalkBlock.Type.values(), t -> t.id).fieldOf("sidewalk").forGetter(p -> p.sidewalk),
            Codec.intRange(0, MAX_SIDEWALK).fieldOf("sidewalk_width").forGetter(p -> p.sidewalkWidth),
            BuiltInRegistries.BLOCK.byNameCodec().validate(RoadPreset::checkDeco).optionalFieldOf("deco").forGetter(p -> p.deco),
            Codec.intRange(MIN_SPACING, MAX_SPACING).fieldOf("deco_spacing").forGetter(p -> p.decoSpacing),
            StringRepresentable.fromEnum(DecoSide::values).fieldOf("deco_side").forGetter(p -> p.decoSide),
            Codec.intRange(0, MAX_MAST).fieldOf("mast_height").forGetter(p -> p.mastHeight),
            Codec.intRange(0, MAX_FILL).fieldOf("fill").forGetter(p -> p.fill),
            Codec.intRange(0, MAX_CLEAR).fieldOf("clear").forGetter(p -> p.clear),
            Extras.CODEC.forGetter(p -> new Extras(p.median, p.medianRail, p.hardShoulder, p.cyclePath, p.dash, p.maxGrade,
                    p.curveSmooth, p.slopeSmooth, p.fullBlocks, p.rounding))).apply(i, RoadPreset::new));
    public static final StreamCodec<ByteBuf, RoadPreset> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public Surface surface;
    public int lanes;
    public int laneWidth;
    public Optional<Marking.RollerSettings> centerLine;
    public Optional<Marking.RollerSettings> laneLine;
    public Optional<Marking.RollerSettings> edgeLine;
    public Optional<CurbBlock.Type> curb;
    public SidewalkBlock.Type sidewalk;
    /** 0 = no sidewalk. */
    public int sidewalkWidth;
    public Optional<Block> deco;
    public int decoSpacing;
    public DecoSide decoSide;
    /** Lamp posts below a lamp; other decoration stands on the ground. */
    public int mastHeight;
    /** Blocks filled below the road where there is no ground. */
    public int fill;
    /** Blocks cleared above the road. */
    public int clear;
    /** Green strip between the two directions; 0 = none. */
    public int median;
    /** Guard rail in the middle of the median. */
    public boolean medianRail;
    /** Hard shoulder on both outer sides. */
    public int hardShoulder;
    /** Red cycle path between curb and sidewalk. */
    public int cyclePath;
    /** Length of a dash of center and lane line, the gap is twice as long; 0 = unbroken. */
    public int dash;
    /** Steepest slope in percent when the road follows the ground; 0 = straight from point to point. */
    public int maxGrade;
    /** 0 = straight lines with corners, 1 = curve through every point, more = wider curve that cuts the corners. */
    public int curveSmooth;
    /** How evenly the slope is spread along the road, see {@link RoadHeights}. */
    public int slopeSmooth;
    /** Level stretches lie flush in the ground as whole blocks; layers only where the road climbs. */
    public boolean fullBlocks;
    public Rounding rounding;

    private RoadPreset(Surface surface, int lanes, int laneWidth, Lines lines, Optional<CurbBlock.Type> curb,
            SidewalkBlock.Type sidewalk, int sidewalkWidth, Optional<Block> deco, int decoSpacing, DecoSide decoSide,
            int mastHeight, int fill, int clear, Extras extras) {
        this.surface = surface;
        this.lanes = lanes;
        this.laneWidth = laneWidth;
        this.centerLine = lines.center;
        this.laneLine = lines.lane;
        this.edgeLine = lines.edge;
        this.curb = curb;
        this.sidewalk = sidewalk;
        this.sidewalkWidth = sidewalkWidth;
        this.deco = deco;
        this.decoSpacing = decoSpacing;
        this.decoSide = decoSide;
        this.mastHeight = mastHeight;
        this.fill = fill;
        this.clear = clear;
        this.median = extras.median;
        this.medianRail = extras.medianRail;
        this.hardShoulder = extras.hardShoulder;
        this.cyclePath = extras.cyclePath;
        this.dash = extras.dash;
        this.maxGrade = Math.min(extras.grade, MAX_GRADE); // older presets go up to 12
        this.curveSmooth = extras.curveSmooth;
        this.slopeSmooth = extras.slopeSmooth;
        this.fullBlocks = extras.fullBlocks;
        this.rounding = extras.rounding;
    }

    /** In singleplayer a packet hands over the object itself, which the screen may still edit. */
    public RoadPreset copy() {
        return CODEC.parse(JsonOps.INSTANCE, CODEC.encodeStart(JsonOps.INSTANCE, this).getOrThrow()).getOrThrow();
    }

    /** What one block across the road is. {@code mirrored}: an edge line that lies on the right side of its block. */
    public record Strip(RoadPlan.Part part, Optional<Marking.RollerSettings> line, boolean dashed, boolean mirrored) {}

    /** The cross-section from left to right, one entry per block. */
    public List<Strip> section() {
        List<Strip> strips = new ArrayList<>();
        add(strips, RoadPlan.Part.SIDEWALK, sidewalkWidth);
        add(strips, RoadPlan.Part.CYCLE_PATH, cyclePath);
        add(strips, RoadPlan.Part.CURB, curb.isPresent() ? 1 : 0);
        add(strips, RoadPlan.Part.ROAD, hardShoulder);
        int left = divided() ? lanes / 2 : lanes;
        carriageway(strips, left);
        if (divided()) {
            add(strips, RoadPlan.Part.MEDIAN, median);
            carriageway(strips, lanes - left);
        }
        add(strips, RoadPlan.Part.ROAD, hardShoulder);
        add(strips, RoadPlan.Part.CURB, curb.isPresent() ? 1 : 0);
        add(strips, RoadPlan.Part.CYCLE_PATH, cyclePath);
        add(strips, RoadPlan.Part.SIDEWALK, sidewalkWidth);
        return strips;
    }

    private boolean divided() {
        return median > 0 && lanes > 1;
    }

    private static void add(List<Strip> strips, RoadPlan.Part part, int count) {
        for (int i = 0; i < count; i++) {
            strips.add(new Strip(part, Optional.empty(), false, false));
        }
    }

    private void carriageway(List<Strip> strips, int count) {
        for (int lane = 0; lane < count; lane++) {
            if (lane > 0) {
                boolean center = !divided() && lanes % 2 == 0 && lane == lanes / 2;
                // With two lanes each way the middle must not be crossed: no gaps.
                strips.add(new Strip(RoadPlan.Part.ROAD, center ? centerLine : laneLine, dash > 0 && !(center && lanes > 2), false));
            }
            for (int i = 0; i < laneWidth; i++) {
                boolean first = lane == 0 && i == 0;
                boolean last = lane == count - 1 && i == laneWidth - 1;
                strips.add(new Strip(RoadPlan.Part.ROAD, first || last ? edgeLine : Optional.empty(), false, last));
            }
        }
    }

    /** Is there a dash at this distance from the start of the road? */
    public boolean dashAt(double along) {
        return along % (3 * dash) < dash;
    }

    /** Width between the curbs: hard shoulders, lanes, lines between them and median. */
    public int roadWidth() {
        return (int) section().stream().filter(s -> s.part == RoadPlan.Part.ROAD || s.part == RoadPlan.Part.MEDIAN).count();
    }

    /**
     * German road types by translation key, 1 block = 1 m. Build-up after RAA, RAL and RASt 06, dashes after RMS: motorway 6/12 m,
     * outside towns 4/8 m, in towns 3/6 m. Cars are 3 blocks wide, so every lane and hard shoulder has 4 instead of the real 2.75 to 3.75 m.
     */
    public static Map<String, RoadPreset> catalog() {
        Map<String, RoadPreset> map = new LinkedHashMap<>();
        Lines thin = new Lines(line(Marking.Pattern.CONNECTING_THIN), line(Marking.Pattern.CONNECTING_THIN), Optional.empty());
        Lines town = new Lines(line(Marking.Pattern.CONNECTING_LINE), line(Marking.Pattern.CONNECTING_LINE), line(Marking.Pattern.CONNECTING_LINE));
        Lines edged = new Lines(thin.center, thin.lane, line(Marking.Pattern.CONNECTING_THIN));
        Lines divided = new Lines(line(Marking.Pattern.CONNECTING_DOUBLE), thin.lane, edged.edge);
        Lines none = new Lines(Optional.empty(), Optional.empty(), Optional.empty());
        Optional<Block> rail = Optional.of(ModRegistry.GUARD_RAIL.get());
        Optional<Block> posts = Optional.of(ModRegistry.DELINEATOR.get());
        Optional<Block> lamps = Optional.of(ModRegistry.MAST_LAMP.get());
        Optional<CurbBlock.Type> curb = Optional.of(CurbBlock.Type.CONCRETE);
        SidewalkBlock.Type slabs = SidewalkBlock.Type.CONCRETE;
        map.put("preset.avoraroads.motorway4", new RoadPreset(Surface.DARK_ASPHALT, 4, 4, divided, Optional.empty(), slabs, 0,
                rail, 1, DecoSide.BOTH, 0, 12, 8, new Extras(4, true, 4, 0, 6, 4, 5, 5, true, Rounding.SLIGHT)));
        map.put("preset.avoraroads.motorway6", new RoadPreset(Surface.DARK_ASPHALT, 6, 4, divided, Optional.empty(), slabs, 0,
                rail, 1, DecoSide.BOTH, 0, 12, 8, new Extras(4, true, 4, 0, 6, 4, 5, 5, true, Rounding.SLIGHT)));
        map.put("preset.avoraroads.federal4", new RoadPreset(Surface.ASPHALT, 4, 4, divided, Optional.empty(), slabs, 0,
                posts, 50, DecoSide.BOTH, 0, 10, 8, new Extras(2, true, 0, 0, 4, 5, 4, 5, true, Rounding.SLIGHT)));
        map.put("preset.avoraroads.federal", new RoadPreset(Surface.ASPHALT, 2, 4, edged, Optional.empty(), slabs, 0,
                posts, 50, DecoSide.BOTH, 0, 8, 7, new Extras(0, false, 0, 0, 4, 6, 3, 5, true, Rounding.SLIGHT)));
        map.put("preset.avoraroads.country", new RoadPreset(Surface.ASPHALT, 2, 4, new Lines(Optional.empty(), Optional.empty(), line(Marking.Pattern.CONNECTING_DASHED)),
                Optional.empty(), slabs, 0, posts, 50, DecoSide.BOTH, 0, 6, 6, new Extras(0, false, 0, 0, 4, 6, 2, 5, true, Rounding.SLIGHT)));
        map.put("preset.avoraroads.city", new RoadPreset(Surface.ASPHALT, 2, 4, town, Optional.empty(), slabs, 2,
                lamps, 30, DecoSide.ALTERNATE, 5, 4, 7, new Extras(0, false, 0, 0, 3, 6, 1, 5, true, Rounding.SLIGHT)));
        map.put("preset.avoraroads.residential", new RoadPreset(Surface.ASPHALT, 2, 4, none, curb, slabs, 2,
                lamps, 30, DecoSide.ALTERNATE, 4, 4, 6, new Extras(0, false, 0, 0, 0, 6, 1, 5, true, Rounding.SLIGHT)));
        map.put("preset.avoraroads.living", new RoadPreset(Surface.INTERLOCK_PAVING, 2, 4, none, Optional.empty(), SidewalkBlock.Type.PAVED, 1,
                lamps, 30, DecoSide.ALTERNATE, 4, 3, 6, new Extras(0, false, 0, 0, 0, 6, 1, 5, true, Rounding.SLIGHT)));
        map.put("preset.avoraroads.cycle", new RoadPreset(Surface.RED_ASPHALT, 1, 3, none, Optional.empty(), slabs, 0,
                Optional.empty(), 30, DecoSide.BOTH, 0, 3, 4, new Extras(0, false, 0, 0, 0, 6, 1, 5, true, Rounding.SLIGHT)));
        map.put("preset.avoraroads.track", new RoadPreset(Surface.GRAVEL, 1, 4, none, Optional.empty(), slabs, 0,
                Optional.empty(), 16, DecoSide.BOTH, 0, 3, 5, new Extras(0, false, 0, 0, 0, 6, 1, 5, true, Rounding.SLIGHT)));
        return map;
    }

    private static Optional<Marking.RollerSettings> line(Marking.Pattern pattern) {
        return Optional.of(new Marking.RollerSettings(pattern, Marking.Color.WHITE));
    }

    private static <T> Codec<T> byId(T[] values, Function<T, String> id) {
        return Codec.stringResolver(id, s -> Arrays.stream(values).filter(v -> id.apply(v).equals(s)).findFirst().orElse(null));
    }

    private static DataResult<Block> checkDeco(Block block) {
        return ModRegistry.DECO.stream().anyMatch(d -> d.get() == block) ? DataResult.success(block)
                : DataResult.error(() -> block + " is not an AvoraRoads decoration");
    }
}
