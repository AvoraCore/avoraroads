// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.planner;

import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.DecoBlock;
import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.MastLampBlock;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import io.github.avoracore.avoraroads.block.Surface;
import io.github.avoracore.avoraroads.block.CurbBlock;
import io.github.avoracore.avoraroads.marking.Cover;
import io.github.avoracore.avoraroads.marking.Marking;
import io.github.avoracore.avoraroads.marking.Patch;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Turns points and a preset into block columns. Knows no level, so client preview and server build match exactly.
 * shortcut: one height per block column, a road cannot cross over itself; build a bridge as a second road.
 */
public final class RoadPlan {
    public static final int MIN_POINTS = 2;
    public static final int MAX_POINTS = 64;
    /** Sum of the straight distances between the points, in blocks. */
    public static final int MAX_LENGTH = 1024;
    private static final double EPS = 1e-4;

    /** Heights in the optional profile are this many blocks apart. */
    public static final int PROFILE_STEP = 8;

    /** PAVING is the cobbled ring and the islands of a roundabout, RIM the stone edge of a sidewalk. SHOULDER is the ground beside the road, where decoration stands if there is no curb or sidewalk. */
    public enum Part { ROAD, MEDIAN, CURB, CYCLE_PATH, SIDEWALK, SHOULDER, PAVING, RIM }

    /** One block column. {@code top} is the height of its surface in pixels (1/16 block). */
    public static final class Column {
        public final int x;
        public final int z;
        public final int top;
        public final Part part;
        /** Horizontal direction towards the middle of the road. */
        public final Direction toRoad;
        /** Lines on top, see {@link RoadPaint}. */
        public final List<Patch> patches = new ArrayList<>();
        /** Pieces of the top, if an edge runs through this block; see {@link RoadBands}. */
        List<RoadBands.Area> areas = List.of();
        public @Nullable BlockState deco;
        private final double offset;

        Column(int x, int z, int top, Part part, Direction toRoad, double offset) {
            this.x = x;
            this.z = z;
            this.top = top;
            this.part = part;
            this.toRoad = toRoad;
            this.offset = offset;
        }

        private Column with(List<RoadBands.Area> areas) {
            this.areas = areas;
            return this;
        }

        /** Y of the block that carries the surface. */
        public int y() {
            return Math.floorDiv(top - 1, 16);
        }

        /** Height of that block in pixels, 1..16. */
        public int height() {
            return top - 16 * y();
        }
    }

    /** Point on the curve; {@code rx, rz} points to the right of the travel direction. */
    private record Sample(double x, double y, double z, double along, double rx, double rz) {
        Sample at(double height) {
            return new Sample(x, height, z, along, rx, rz);
        }
    }

    /** Block a line runs through. */
    private record Step(Column column, double along, Direction travel) {}

    /** Nearest place on the curve found so far for one column; {@code rx, rz} points to the right of the road; {@code past}: blocks behind the last or before the first block. */
    private record Hit(double distance, double offset, double y, double rx, double rz, double past) {}

    /** {@code at} holds the index of the sample that belongs to each point. */
    private record Curve(List<Sample> samples, int[] at) {}

    private final Long2ObjectMap<Column> columns = new Long2ObjectLinkedOpenHashMap<>();
    /** Decoration that does not stand in the middle of a column. */
    private final Map<BlockPos, BlockState> extras = new LinkedHashMap<>();
    private final List<Sample> samples;
    private final @Nullable RoadPiece piece;
    private final RoadPreset preset;
    private final List<RoadPreset.Strip> section;

    public static boolean valid(List<Vec3> points) {
        if (points.size() < MIN_POINTS || points.size() > MAX_POINTS) {
            return false;
        }
        double length = 0;
        for (int i = 0; i < points.size(); i++) {
            Vec3 p = points.get(i);
            // Far outside any world the block arithmetic below would lose its precision.
            if (!(Math.abs(p.x) < 3.0E7 && Math.abs(p.y) < 1.0E4 && Math.abs(p.z) < 3.0E7)) {
                return false;
            }
            length += i == 0 ? 0 : p.distanceTo(points.get(i - 1));
        }
        return length <= MAX_LENGTH && distinct(points).size() >= MIN_POINTS;
    }

    /**
     * @param points at least {@link #MIN_POINTS} points that pass {@link #valid}
     * @param profile heights every {@link #PROFILE_STEP} blocks along the road, or empty to run from point to point
     */
    public RoadPlan(List<Vec3> points, RoadPreset preset, List<Float> profile) {
        this.preset = preset;
        this.piece = null;
        this.section = preset.section();
        List<Sample> curve = curve(distinct(points), preset.curveSmooth).samples;
        this.samples = profile.isEmpty() ? curve : curve.stream().map(s -> s.at(height(profile, s.along))).toList();
        layColumns();
        RoadPaint paint = new RoadPaint(columns);
        for (int i = 0; i < section.size(); i++) {
            if (section.get(i).line().isPresent()) {
                paint(paint, section.get(i), i);
            }
        }
        if (preset.medianRail) {
            railInMedian();
        }
        preset.deco.ifPresent(this::decorate);
        finishEdges();
    }

    /** A junction, see {@link RoadPiece#plan}. */
    RoadPlan(RoadPiece piece, RoadPreset preset) {
        this.preset = preset;
        this.piece = piece;
        this.section = preset.section();
        this.samples = List.of();
        RoadJunction junction = new RoadJunction(piece, preset, section, columns);
        junction.lay();
        finishEdges();
        extras.putAll(junction.signs());
    }

    private void finishEdges() {
        for (Column c : columns.values()) {
            List<RoadBands.Area> areas = switch (preset.rounding) {
                case OFF -> List.of();
                case SLIGHT -> RoadBands.coarse(c.areas);
                case FULL -> c.areas;
            };
            Part whole = c.part == Part.SHOULDER ? null : c.part;
            c.areas = areas.stream().allMatch(a -> a.part() == whole) ? List.of() : areas;
        }
        columns.values().removeIf(c -> c.part == Part.SHOULDER && c.deco == null && c.areas.isEmpty());
    }

    /** Where another road can go on: the last block and the direction that leads away. */
    public record End(Vec3 at, Vec3 away) {}

    public List<End> ends() {
        if (piece != null) {
            return new RoadJunction(piece, preset, section, columns).ends();
        }
        Sample a = samples.getFirst();
        Sample b = samples.getLast();
        return List.of(new End(new Vec3(a.x, a.y, a.z), new Vec3(-a.rz, 0, a.rx)), new End(new Vec3(b.x, b.y, b.z), new Vec3(b.rz, 0, -b.rx)));
    }

    public boolean isJunction() {
        return piece != null;
    }

    private static double height(List<Float> profile, double along) {
        double at = Math.min(along / PROFILE_STEP, profile.size() - 1);
        int i = (int) at;
        return Mth.lerp(at - i, profile.get(i), profile.get(Math.min(i + 1, profile.size() - 1)));
    }

    public Collection<Column> columns() {
        return columns.values();
    }

    public double length() {
        return samples.isEmpty() ? 2 * new RoadJunction(piece, preset, section, columns).reach() + 1 : samples.getLast().along;
    }

    /** The line at the given distance right of the middle, one point per block. */
    public List<Vec3> line(double offset) {
        return samples.stream().map(s -> new Vec3(s.x + s.rx * offset, s.y, s.z + s.rz * offset)).toList();
    }

    /** Distance from the start at which the curve reaches each point. Points too close together count once. */
    public static List<Double> distances(List<Vec3> points, int smooth) {
        Curve curve = curve(distinct(points), smooth);
        return Arrays.stream(curve.at).mapToObj(i -> curve.samples.get(i).along).toList();
    }

    /** Point on the curve at the given distance from the start. */
    public static Vec3 pointAt(List<Vec3> points, int smooth, double along) {
        List<Sample> curve = curve(distinct(points), smooth).samples;
        for (int i = 1; i < curve.size(); i++) {
            Sample a = curve.get(i - 1);
            Sample b = curve.get(i);
            if (along <= b.along) {
                double f = Mth.clamp((along - a.along) / Math.max(EPS, b.along - a.along), 0, 1);
                return new Vec3(Mth.lerp(f, a.x, b.x), Mth.lerp(f, a.y, b.y), Mth.lerp(f, a.z, b.z));
            }
        }
        return points.getLast();
    }

    /** Points on the curve every {@link #PROFILE_STEP} blocks, the last one at or behind the end. */
    public static List<Vec3> profilePoints(List<Vec3> points, int smooth) {
        List<Sample> curve = curve(distinct(points), smooth).samples;
        List<Vec3> result = new ArrayList<>();
        int i = 0;
        for (double along = 0; along < curve.getLast().along + PROFILE_STEP; along += PROFILE_STEP) {
            while (i < curve.size() - 1 && curve.get(i).along < along) {
                i++;
            }
            result.add(new Vec3(curve.get(i).x, curve.get(i).y, curve.get(i).z));
        }
        return result;
    }

    /** Points less than a block apart (seen from above) would bend the curve wildly. */
    private static List<Vec3> distinct(List<Vec3> points) {
        List<Vec3> result = new ArrayList<>();
        for (Vec3 p : points) {
            if (result.isEmpty() || Math.hypot(p.x - result.getLast().x, p.z - result.getLast().z) >= 1) {
                result.add(p);
            }
        }
        return result;
    }

    /**
     * Centripetal Catmull-Rom spline: passes through every point and makes no loops.
     * {@code smooth} 0 takes straight lines instead, above 1 the curve gets evened out and passes the points at some distance.
     */
    private static Curve curve(List<Vec3> points, int smooth) {
        int[] index = new int[points.size()];
        List<Vec3> p = new ArrayList<>(points);
        p.addFirst(points.get(0).scale(2).subtract(points.get(1)));
        p.addLast(points.getLast().scale(2).subtract(points.get(points.size() - 2)));
        List<Vec3> line = new ArrayList<>();
        for (int i = 1; i < p.size() - 2; i++) {
            Vec3 a = p.get(i);
            Vec3 b = p.get(i + 1);
            int steps = Math.max(1, Mth.ceil(a.distanceTo(b)));
            index[i - 1] = line.size();
            for (int s = 0; s < steps; s++) {
                double f = (double) s / steps;
                line.add(smooth == 0 ? a.lerp(b, f) : spline(p.get(i - 1), a, b, p.get(i + 2), f));
            }
        }
        index[points.size() - 1] = line.size();
        line.add(points.getLast());
        if (smooth > 1) {
            line = even(line, smooth);
        }

        List<Sample> result = new ArrayList<>();
        double along = 0;
        for (int i = 0; i < line.size(); i++) {
            Vec3 at = line.get(i);
            Vec3 from = line.get(Math.max(0, i - 1));
            Vec3 to = line.get(Math.min(line.size() - 1, i + 1));
            along += Math.hypot(at.x - from.x, at.z - from.z);
            double length = Math.max(EPS, Math.hypot(to.x - from.x, to.z - from.z));
            result.add(new Sample(at.x, at.y, at.z, along, -(to.z - from.z) / length, (to.x - from.x) / length));
        }
        return new Curve(result, index);
    }

    /** Evens out the curve seen from above; heights and both ends stay. */
    private static List<Vec3> even(List<Vec3> line, int smooth) {
        Vec3 start = line.getFirst(); // far from the middle of the world the numbers would be too large for an exact result
        double reach = 3 * Math.pow(1.4, smooth - 2);
        double[] x = RoadHeights.smooth(line.stream().mapToDouble(p -> p.x - start.x).toArray(), reach);
        double[] z = RoadHeights.smooth(line.stream().mapToDouble(p -> p.z - start.z).toArray(), reach);
        List<Vec3> result = new ArrayList<>();
        for (int i = 0; i < line.size(); i++) {
            result.add(new Vec3(start.x + x[i], line.get(i).y, start.z + z[i]));
        }
        return result;
    }

    private static Vec3 spline(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, double f) {
        double t1 = Math.sqrt(p0.distanceTo(p1));
        double t2 = t1 + Math.sqrt(p1.distanceTo(p2));
        double t3 = t2 + Math.sqrt(p2.distanceTo(p3));
        double t = Mth.lerp(f, t1, t2);
        Vec3 a1 = p0.lerp(p1, t / t1);
        Vec3 a2 = p1.lerp(p2, (t - t1) / (t2 - t1));
        Vec3 a3 = p2.lerp(p3, (t - t2) / (t3 - t2));
        Vec3 b1 = a1.lerp(a2, t / t2);
        Vec3 b2 = a2.lerp(a3, (t - t1) / (t3 - t1));
        Vec3 c = b1.lerp(b2, (t - t1) / (t2 - t1));
        // Without the clamp a flat stretch would dip before the next slope.
        return new Vec3(c.x, Mth.clamp(c.y, Math.min(p1.y, p2.y), Math.max(p1.y, p2.y)), c.z);
    }

    /** Gives every block column near the curve its part of the cross-section. */
    private void layColumns() {
        int width = section.size();
        double reach = width / 2.0 + 1;
        Long2ObjectMap<Hit> hits = new Long2ObjectLinkedOpenHashMap<>();
        for (int i = 0; i + 1 < samples.size(); i++) {
            Sample a = samples.get(i);
            Sample b = samples.get(i + 1);
            double sx = b.x - a.x;
            double sz = b.z - a.z;
            double square = sx * sx + sz * sz;
            if (square < EPS * EPS) {
                continue;
            }
            for (int x = Mth.floor(Math.min(a.x, b.x) - reach); x <= Mth.floor(Math.max(a.x, b.x) + reach); x++) {
                for (int z = Mth.floor(Math.min(a.z, b.z) - reach); z <= Mth.floor(Math.max(a.z, b.z) + reach); z++) {
                    double px = x + 0.5 - a.x;
                    double pz = z + 0.5 - a.z;
                    double t = (px * sx + pz * sz) / square;
                    double past = Math.sqrt(square) * (i == 0 && t < 0 ? -t : i == samples.size() - 2 && t > 1 ? t - 1 : 0);
                    t = Mth.clamp(t, 0, 1);
                    double dx = px - sx * t;
                    double dz = pz - sz * t;
                    double distance = Math.hypot(dx, dz);
                    long key = ChunkPos.pack(x, z);
                    Hit best = hits.get(key);
                    if (distance <= reach && (best == null || distance < best.distance - 1e-9)) {
                        double across = (sx * pz - sz * px) / Math.sqrt(square);
                        boolean plain = past > 0 || distance < 0.1;
                        double offset = plain ? across : across >= 0 ? distance : -distance;
                        // Beside a bend the nearest place is a corner of the line: there the direction to it counts.
                        double length = plain ? Math.sqrt(square) : offset;
                        hits.put(key, new Hit(distance, offset, Mth.lerp(t, a.y, b.y), (plain ? -sz : dx) / length, (plain ? sx : dz) / length, past));
                    }
                }
            }
        }
        double slope = 0;
        for (int i = 1; i < samples.size(); i++) {
            Sample a = samples.get(i - 1);
            Sample b = samples.get(i);
            slope = b.along - a.along < EPS ? slope : Math.max(slope, Math.abs(b.y - a.y) * 16 / (b.along - a.along));
        }
        int step = RoadHeights.step(slope);
        RoadBands bands = new RoadBands().add(0, null);
        for (int i = 0; i < width; i++) {
            bands.add(i + 1, section.get(i).part());
        }
        bands.add(RoadBands.FAR, null);
        for (Long2ObjectMap.Entry<Hit> e : hits.long2ObjectEntrySet()) {
            Hit hit = e.getValue();
            // Counted from the left edge of the road. An even road lies half a block aside on the grid, see middle().
            double value = hit.offset - middle(0, hit.rx, hit.rz) + 0.5;
            if (value < -1 || value > width + 1) {
                continue;
            }
            Part part = bands.at(value);
            double side = Math.signum(hit.offset);
            Column column = new Column(ChunkPos.getX(e.getLongKey()), ChunkPos.getZ(e.getLongKey()), step * (int) Math.round(hit.y * 16 / step + 0.01), part == null ? Part.SHOULDER : part,
                    Direction.getApproximateNearest(-hit.rx * side, 0, -hit.rz * side), hit.offset);
            column.areas = bands.cut(value, hit.rx, hit.rz, RoadBands.BLOCK);
            if (hit.past > EPS) {
                // The road ends with the edge of its last block, at any angle.
                double extent = (Math.abs(hit.rx) + Math.abs(hit.rz)) / 2;
                if (hit.past - 0.5 >= extent - EPS) {
                    continue;
                }
                boolean start = Math.hypot(column.x + 0.5 - samples.getFirst().x, column.z + 0.5 - samples.getFirst().z)
                        < Math.hypot(column.x + 0.5 - samples.getLast().x, column.z + 0.5 - samples.getLast().z);
                double ax = start ? -hit.rz : hit.rz;
                double az = start ? hit.rx : -hit.rx;
                column.areas = bands.cut(value, hit.rx, hit.rz, RoadPaint.cut(RoadBands.BLOCK, -ax, -az, hit.past - 0.5));
                column.areas.addAll(new RoadBands().add(RoadBands.FAR, null).cut(0, ax, az, RoadPaint.cut(RoadBands.BLOCK, ax, az, 0.5 - hit.past)));
                if (hit.past > 0.5) {
                    column = new Column(column.x, column.z, column.top, Part.SHOULDER, column.toRoad, column.offset).with(column.areas);
                }
            }
            columns.put(e.getLongKey(), column);
        }
    }

    /** Distance of the middle of a strip from the curve. An even road has no middle block and lies half a block aside on the grid. */
    private double middle(int index, double rx, double rz) {
        double aside = section.size() % 2 == 0 ? 0.5 * (1 - RoadPaint.skew(rx, rz)) * (rx + rz >= 0 ? -1 : 1) : 0;
        return index + 0.5 - section.size() / 2.0 + aside;
    }

    /** Blocks under the line {@code index} blocks from the left edge, each sharing a side with the next one. */
    private List<Step> steps(int index) {
        List<Step> result = new ArrayList<>();
        int lastX = 0;
        int lastZ = 0;
        boolean first = true;
        for (int i = 0; i + 1 < samples.size(); i++) {
            Sample a = samples.get(i);
            Sample b = samples.get(i + 1);
            for (int s = 0; s <= 16; s++) {
                double f = s / 16.0;
                double offset = Mth.lerp(f, middle(index, a.rx, a.rz), middle(index, b.rx, b.rz));
                double px = Mth.lerp(f, a.x + a.rx * offset, b.x + b.rx * offset);
                double pz = Mth.lerp(f, a.z + a.rz * offset, b.z + b.rz * offset);
                int x = Mth.floor(px);
                int z = Mth.floor(pz);
                if (!first && x == lastX && z == lastZ) {
                    continue;
                }
                Direction travel = Direction.getApproximateNearest(b.x - a.x, 0, b.z - a.z);
                double along = Mth.lerp(f, a.along, b.along);
                if (!first && x != lastX && z != lastZ) {
                    // Diagonal step: fill the corner nearer to the line.
                    boolean viaX = Math.hypot(x + 0.5 - px, lastZ + 0.5 - pz) <= Math.hypot(lastX + 0.5 - px, z + 0.5 - pz);
                    add(result, viaX ? x : lastX, viaX ? lastZ : z, offset, along, travel);
                }
                add(result, x, z, offset, along, travel);
                lastX = x;
                lastZ = z;
                first = false;
            }
        }
        return result;
    }

    /** In tight curves an inner line folds back over the road; those blocks belong to another part and are dropped. */
    private void add(List<Step> steps, int x, int z, double offset, double along, Direction travel) {
        Column column = columns.get(ChunkPos.pack(x, z));
        if (column != null && Math.abs(column.offset - offset) <= 1.25) {
            steps.add(new Step(column, along, travel));
        }
    }

    private void paint(RoadPaint paint, RoadPreset.Strip strip, int index) {
        Marking.RollerSettings line = strip.line().orElseThrow();
        // The line starts and ends with the outer edges of the first and last block.
        double end = length() + 0.5;
        int i = 0;
        for (int cell = 0; cell - 0.5 < end - EPS; cell++) {
            if (strip.dashed() && !preset.dashAt(cell + 0.5)) {
                continue;
            }
            double from = cell - 0.5;
            double to = Math.min(end, cell + 0.5);
            while (i + 2 < samples.size() && samples.get(i + 1).along < from) {
                i++;
            }
            RoadPaint.Spot a = spot(from, i);
            RoadPaint.Spot half = spot((from + to) / 2, i);
            RoadPaint.Spot b = spot(to, i);
            boolean bent = a.rx() * b.rx() + a.rz() * b.rz() < 0.9999;
            double middle = lineOffset(index, strip, half);
            // In tight curves an inner line runs back over the road; there it belongs to another part and is dropped.
            Column column = columns.get(ChunkPos.pack(Mth.floor(half.x() + half.rx() * middle), Mth.floor(half.z() + half.rz() * middle)));
            if (column == null || Math.abs(column.offset - middle) > 1.25) {
                continue;
            }
            double v = to - from;
            if (bent) {
                paint.lay(a, lineOffset(index, strip, a), v, half, middle, v / 2, line.pattern(), line.color(), strip.mirrored());
                paint.lay(half, middle, v / 2, b, lineOffset(index, strip, b), 0, line.pattern(), line.color(), strip.mirrored());
            } else {
                paint.lay(a, lineOffset(index, strip, a), v, b, lineOffset(index, strip, b), 0, line.pattern(), line.color(), strip.mirrored());
            }
        }
    }

    private double lineOffset(int index, RoadPreset.Strip strip, RoadPaint.Spot at) {
        boolean left = index == 0 || section.get(index - 1).part() != Part.ROAD;
        boolean right = index == section.size() - 1 || section.get(index + 1).part() != Part.ROAD;
        double inset = left == right ? 0 : RoadPaint.inset(strip.line().orElseThrow().pattern(), RoadPaint.skew(at.rx(), at.rz()));
        return middle(index, at.rx(), at.rz()) + (right ? -inset : inset);
    }

    /** Place on the curve, or straight on past its ends; {@code i}: a sample at or before it. */
    private RoadPaint.Spot spot(double along, int i) {
        while (i + 2 < samples.size() && samples.get(i + 1).along < along) {
            i++;
        }
        Sample a = samples.get(i);
        Sample b = samples.get(i + 1);
        double f = (along - a.along) / Math.max(EPS, b.along - a.along);
        double g = Mth.clamp(f, 0, 1);
        double rx = Mth.lerp(g, a.rx, b.rx);
        double rz = Mth.lerp(g, a.rz, b.rz);
        double length = Math.max(EPS, Math.hypot(rx, rz));
        return new RoadPaint.Spot(Mth.lerp(f, a.x, b.x), Mth.lerp(f, a.z, b.z), rx / length, rz / length);
    }

    private void railInMedian() {
        int first = 0;
        int count = 0;
        for (int i = 0; i < section.size(); i++) {
            if (section.get(i).part() == Part.MEDIAN) {
                first = count++ == 0 ? i : first;
            }
        }
        if (count > 0) {
            for (Step s : steps(first + count / 2)) {
                if (s.column.part == Part.MEDIAN) {
                    s.column.deco = ModRegistry.GUARD_RAIL.get().defaultBlockState();
                }
            }
        }
    }

    /** Decoration stands on the outermost column: sidewalk, curb or, without both, the ground beside the road. */
    private void decorate(Block block) {
        int left = section.getFirst().part() == Part.ROAD ? -1 : 0;
        for (boolean right : new boolean[] {false, true}) {
            if (preset.decoSide == (right ? RoadPreset.DecoSide.LEFT : RoadPreset.DecoSide.RIGHT)) {
                continue;
            }
            int last = -1;
            for (Step s : steps(right ? section.size() - 1 - left : left)) {
                int slot = (int) (s.along / preset.decoSpacing);
                boolean wanted = preset.decoSpacing == 1 || slot > last;
                last = Math.max(last, slot);
                if (!wanted || s.column.part == Part.ROAD || preset.decoSide == RoadPreset.DecoSide.ALTERNATE && slot % 2 == (right ? 0 : 1)) {
                    continue;
                }
                BlockState state = block.defaultBlockState();
                if (state.hasProperty(DecoBlock.Directional.FACING)) {
                    // Delineators show their reflectors to oncoming drivers, everything else faces the road.
                    Direction facing = block != ModRegistry.DELINEATOR.get() ? s.column.toRoad : right ? s.travel.getOpposite() : s.travel;
                    state = state.setValue(DecoBlock.Directional.FACING, facing);
                }
                s.column.deco = state;
            }
        }
    }

    /**
     * Block that carries the surface of a column. Everything is level: road, curb and sidewalk.
     *
     * @param ground what is there now, see {@link RoadBuilder#ground}
     * @return null if the ground can stay as it is
     */
    public @Nullable BlockState surface(Column c, @Nullable BlockState ground) {
        Part part = c.part;
        if (part == Part.SHOULDER) {
            if (ground == null && c.deco == null || ground != null && c.areas.isEmpty() && c.height() == LayeredBlock.MAX_HEIGHT) {
                return null;
            }
            part = c.areas.stream().map(RoadBands.Area::part).filter(p -> p != null && p != Part.RIM).findFirst().orElse(Part.SHOULDER);
        }
        List<Cover> covers = covers(c, ground);
        // Sidewalk blocks cannot carry covers; the stone of their rim can.
        BlockState state = material(part == Part.SIDEWALK && !covers.isEmpty() ? Part.RIM : part).setValue(LayeredBlock.HEIGHT, c.height());
        return c.patches.isEmpty() && covers.isEmpty() ? state : state.setValue(RoadSurfaceBlock.MARKED, true);
    }

    /** Look of the top where more than one thing lies on it. Without ground at the same height the road keeps the stepped edge of its blocks. */
    public List<Cover> covers(Column c, @Nullable BlockState ground) {
        if (c.areas.isEmpty()) {
            return c.part == Part.SHOULDER && ground != null ? List.of(new Cover(ground, FULL)) : List.of();
        }
        BlockState beside = ground != null ? ground : material(c.part == Part.SHOULDER ? Part.SHOULDER : c.part);
        return c.areas.stream().map(a -> new Cover(a.part() == null ? beside : material(a.part()), a.corners())).toList();
    }

    private static final List<Integer> FULL = List.of(0, Patch.UNIT, Patch.UNIT << 16 | Patch.UNIT, Patch.UNIT << 16);

    private BlockState material(Part part) {
        return switch (part) {
            case ROAD -> surfaceBlock(preset.surface);
            case CURB -> surfaceBlock(preset.curb.orElse(CurbBlock.Type.CONCRETE).flat);
            case SIDEWALK -> ModRegistry.SIDEWALKS.get(preset.sidewalk).get().defaultBlockState();
            case CYCLE_PATH -> surfaceBlock(Surface.RED_ASPHALT);
            case SHOULDER, MEDIAN -> surfaceBlock(Surface.GRASS);
            case PAVING -> surfaceBlock(Surface.COBBLE_PAVING);
            case RIM -> surfaceBlock(Surface.CURB_STONE);
        };
    }

    private static BlockState surfaceBlock(Surface surface) {
        return ModRegistry.SURFACES.get(surface).get().defaultBlockState();
    }

    /** All decoration with the posts below it, from the bottom up. */
    public Map<BlockPos, BlockState> decoration() {
        Map<BlockPos, BlockState> result = new LinkedHashMap<>();
        for (Column c : columns.values()) {
            if (c.deco != null) {
                BlockPos pos = new BlockPos(c.x, c.y() + 1, c.z);
                int mast = mast(c.deco);
                for (int i = 0; i < mast; i++) {
                    result.put(pos.above(i), ModRegistry.LAMP_POST.get().defaultBlockState());
                }
                result.put(pos.above(mast), c.deco);
            }
        }
        result.putAll(extras);
        return result;
    }

    /** Lamp posts below the decoration of a column. */
    private int mast(BlockState deco) {
        return deco.getBlock() instanceof MastLampBlock || deco.is(ModRegistry.STREET_LAMP.get()) ? preset.mastHeight : 0;
    }
}
