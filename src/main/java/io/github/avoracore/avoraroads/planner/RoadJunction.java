// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.planner;

import io.github.avoracore.avoraroads.marking.Marking;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.traffic.PoleBlock;
import io.github.avoracore.avoraroads.traffic.PoleMountedBlock;
import io.github.avoracore.avoraroads.traffic.RoadSign;
import io.github.avoracore.avoraroads.traffic.RoadSignBlock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Crossing, roundabout or turning circle. One function gives the distance of a place from the edge of the roadway, negative on it;
 * curb, cycle path and sidewalk follow it outwards like rings, so every corner comes out round.
 */
final class RoadJunction {
    private static final double EPS = 1e-4;
    /** Cars are 3 blocks wide and swing out in a circle. */
    private static final int MIN_RING = 6;
    /** Radius of the corners where a road enters a circle. Small, so that the circle stays visible as one. */
    private static final int ENTRY = 5;
    /** Blocks by which the lanes of an arm move apart for the island between them. */
    private static final double FLARE = 1;
    /** Cobbled ring around the green island, for the rear wheels of trucks. */
    private static final int APRON = 2;
    /** Stone edge of an island between the lanes. */
    private static final double KERB = 0.3;
    /** Room for one car between zebra crossing and roundabout. */
    private static final int ZEBRA = 5;
    private static final int ZEBRA_ROWS = 4;

    private final RoadPiece piece;
    private final RoadPreset preset;
    private final List<RoadPreset.Strip> section;
    private final Long2ObjectMap<RoadPlan.Column> columns;
    private final List<Direction> arms = new ArrayList<>();
    private final boolean circle;
    private final boolean island;
    /** First strip of the roadway. */
    private final int first;
    private final int width;
    private final double half;
    private final double corner;
    private final double outer;
    private final double inner;
    /** Block row of an arm with the stop line; behind it the arm looks like the road. */
    private final int mouth;
    private final boolean zebra;
    /** Last block row of the islands between the lanes, 0 without them. */
    private final int splitter;
    /** Middle of the junction. Even roads have it on the corner of a block. */
    private final double cx;
    private final double cz;
    private final double aside;

    RoadJunction(RoadPiece piece, RoadPreset preset, List<RoadPreset.Strip> section, Long2ObjectMap<RoadPlan.Column> columns) {
        this.piece = piece;
        this.preset = preset;
        this.section = section;
        this.columns = columns;
        this.width = preset.roadWidth();
        this.first = (section.size() - width) / 2;
        this.half = width / 2.0;
        this.aside = width % 2 == 0 ? 0.5 : 0;
        this.cx = Mth.floor(piece.at().x) + 0.5 - aside;
        this.cz = Mth.floor(piece.at().z) + 0.5 - aside;
        Direction back = piece.facing().getOpposite();
        arms.add(back);
        if (piece.kind() != RoadPiece.Kind.TURNING_CIRCLE) {
            arms.add(back.getClockWise());
            arms.add(back.getCounterClockWise());
        }
        if (piece.kind() == RoadPiece.Kind.CROSSING || piece.kind() == RoadPiece.Kind.ROUNDABOUT) {
            arms.add(piece.facing());
        }
        this.island = piece.kind() == RoadPiece.Kind.ROUNDABOUT || piece.kind() == RoadPiece.Kind.ROUNDABOUT_TEE;
        this.circle = island || piece.kind() == RoadPiece.Kind.TURNING_CIRCLE;
        int ring = Math.max(MIN_RING, preset.laneWidth + 2);
        this.outer = circle ? Math.max(piece.size(), Math.max(half + 2, island ? ring + APRON + 4 : 0)) : 0;
        this.inner = island ? outer - ring : 0;
        this.corner = circle ? ENTRY : piece.size();
        this.mouth = circle ? Mth.ceil(outer) + 1 : Mth.ceil(half) + 2;
        this.zebra = island && preset.sidewalkWidth > 0 && painted();
        // Roads with a median are divided already.
        this.splitter = island && preset.lanes > 1 && preset.lanes % 2 == 0 && section.stream().noneMatch(s -> s.part() == RoadPlan.Part.MEDIAN)
                ? mouth + (zebra ? ZEBRA + ZEBRA_ROWS + 5 : 10) : 0;
    }

    int reach() {
        double straight = circle ? Math.sqrt(Math.max(0, Mth.square(outer + corner) - Mth.square(half + corner))) : half + corner;
        return Math.max(Mth.ceil(straight), Math.max(splitter, mouth + (zebra ? ZEBRA + ZEBRA_ROWS : 0))) + 4;
    }

    List<RoadPlan.End> ends() {
        Vec3 at = new Vec3(Mth.floor(piece.at().x) + 0.5, piece.at().y, Mth.floor(piece.at().z) + 0.5);
        return arms.stream().map(d -> new RoadPlan.End(at.add(d.getUnitVec3().scale(reach())), d.getUnitVec3())).toList();
    }

    /** Roads without lines get junctions without lines. */
    private boolean painted() {
        return preset.centerLine.isPresent() || preset.edgeLine.isPresent();
    }

    // ---------------------------------------------------------------- shape

    private double edge(double x, double z) {
        if (piece.kind() == RoadPiece.Kind.CROSSING) {
            return join(Math.abs(x) - half, Math.abs(z) - half, corner);
        }
        if (piece.kind() == RoadPiece.Kind.TEE) {
            double ahead = x * piece.facing().getStepX() + z * piece.facing().getStepZ();
            return join(Math.abs(ahead) - half, arm(x, z, arms.getFirst()), corner);
        }
        double nearest = Double.MAX_VALUE;
        for (Direction d : arms) {
            nearest = Math.min(nearest, arm(x, z, d));
        }
        return join(Math.hypot(x, z) - outer, nearest, corner);
    }

    /** Distance from the edge of a road that starts in the middle and runs towards {@code d}. */
    private double arm(double x, double z, Direction d) {
        double out = x * d.getStepX() + z * d.getStepZ();
        return Math.max(Math.abs(x * d.getStepZ() - z * d.getStepX()) - half - flare(out), -out);
    }

    /** How far each lane lies further outside than on the road, {@code out} blocks from the middle. */
    private double flare(double out) {
        return splitter == 0 ? 0 : FLARE * Mth.clamp((splitter + 1 - out) / (splitter - mouth), 0, 1);
    }

    /** Distance from both shapes together, with the corner between them rounded. */
    private static double join(double a, double b, double radius) {
        return Math.max(radius, Math.min(a, b)) - Math.hypot(Math.max(radius - a, 0), Math.max(radius - b, 0));
    }

    void lay() {
        int reach = reach();
        int size = Math.max(reach, Mth.ceil(outer + half) + section.size());
        int top = (int) Math.round(piece.at().y * 16);
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                int bx = dx;
                int bz = dz;
                if (arms.stream().noneMatch(d -> bx * d.getStepX() + bz * d.getStepZ() > reach)) {
                    column(Mth.floor(piece.at().x) + dx, Mth.floor(piece.at().z) + dz, top, dx + aside, dz + aside);
                }
            }
        }
        if (painted()) {
            RoadPaint paint = new RoadPaint(columns);
            arms.forEach(d -> paintArm(paint, d));
            preset.edgeLine.ifPresent(line -> paintEdges(paint, line));
        }
    }

    private void column(int bx, int bz, int top, double x, double z) {
        double distance = edge(x, z);
        double radius = Math.hypot(x, z);
        RoadBands bands;
        double value;
        double gx;
        double gz;
        if (island && radius < inner + 1) {
            bands = new RoadBands().add(0, RoadPlan.Part.ROAD).add(APRON, RoadPlan.Part.PAVING).add(APRON + 1, RoadPlan.Part.CURB).add(RoadBands.FAR, RoadPlan.Part.MEDIAN);
            value = inner - radius;
            gx = -x / Math.max(EPS, radius);
            gz = -z / Math.max(EPS, radius);
            // A low mound: drivers look into the circle, not across it.
            top += Mth.clamp((int) ((value - APRON - 1) * 3), 0, 16);
        } else {
            bands = new RoadBands().add(0, RoadPlan.Part.ROAD);
            for (int i = first + width; i < section.size(); i++) {
                bands.add(i - first - width + 1, section.get(i).part());
            }
            bands.add(RoadBands.FAR, null);
            value = distance;
            gx = (edge(x + 0.01, z) - edge(x - 0.01, z)) / 0.02;
            gz = (edge(x, z + 0.01) - edge(x, z - 0.01)) / 0.02;
            double length = Math.max(EPS, Math.hypot(gx, gz));
            gx /= length;
            gz /= length;
        }
        RoadPlan.Part part = bands.at(value);
        List<RoadBands.Area> areas = bands.cut(value, gx, gz, RoadBands.BLOCK);
        if (part == RoadPlan.Part.ROAD && areas.isEmpty()) {
            for (Direction d : arms) {
                double out = x * d.getStepX() + z * d.getStepZ();
                double across = x * d.getStepZ() - z * d.getStepX();
                int row = (int) Math.round(out - aside * (d.getStepX() + d.getStepZ()));
                if (out > mouth + 0.6 && Math.abs(across) < half) {
                    part = section.get(first + Mth.floor(across + half)).part();
                }
                double wide = 0.5 + flare(out);
                if (splitter > 0 && row >= mouth && row <= splitter && !(zebra && isZebra(row)) && Math.abs(across) < wide + 0.5) {
                    RoadBands nose = new RoadBands().add(-KERB, RoadPlan.Part.PAVING).add(0, RoadPlan.Part.CURB).add(RoadBands.FAR, RoadPlan.Part.ROAD);
                    part = nose.at(Math.abs(across) - wide);
                    areas = new ArrayList<>();
                    for (int side : new int[] {-1, 1}) { // both halves of the island have their own edge
                        List<double[]> shape = RoadPaint.cut(RoadBands.BLOCK, side * d.getStepZ(), -side * d.getStepX(), -side * across);
                        if (shape.size() >= 3) {
                            areas.addAll(nose.cut(side * across - wide, side * d.getStepZ(), -side * d.getStepX(), shape));
                        }
                    }
                }
            }
        }
        if (part != null || !areas.isEmpty()) {
            RoadPlan.Column column = new RoadPlan.Column(bx, bz, top, part == null ? RoadPlan.Part.SHOULDER : part, Direction.NORTH, 0);
            column.areas = areas;
            columns.put(ChunkPos.pack(bx, bz), column);
        }
    }

    // ---------------------------------------------------------------- signs

    /** Signs for everyone who drives in, on the right behind the sidewalk, and one on every island between the lanes. */
    Map<BlockPos, BlockState> signs() {
        Map<BlockPos, BlockState> result = new LinkedHashMap<>();
        if (!painted() || piece.kind() == RoadPiece.Kind.TURNING_CIRCLE) {
            return result;
        }
        for (Direction d : arms) {
            int row = mouth + 1;
            int side = Mth.floor(half);
            while (!free(d, row, side) && row < reach()) { // near the corner the road is wider: then a little further back
                if (++side > half + outside() + 3) {
                    side = Mth.floor(half);
                    row++;
                }
            }
            if (island) {
                sign(result, d, row, -side, 3, RoadSign.Z205, RoadSign.Z215);
                if (splitter > 0) {
                    sign(result, d, mouth + 2, 0, 1, RoadSign.Z222);
                }
            } else if (piece.kind() == RoadPiece.Kind.TEE) {
                sign(result, d, row, -side, 3, d.getAxis() == piece.facing().getAxis() ? RoadSign.Z205 : RoadSign.Z301);
            } else {
                sign(result, d, row, -side, 3, d.getAxis() == piece.facing().getAxis() ? RoadSign.Z306 : RoadSign.Z206);
            }
        }
        return result;
    }

    /** Blocks of curb, cycle path and sidewalk in front of a sign. */
    private int outside() {
        return Math.max(0, section.size() - first - width - 1);
    }

    private boolean free(Direction d, int row, int left) {
        return edge(place(row, -left, d.getStepX(), -d.getStepZ()), place(row, -left, d.getStepZ(), d.getStepX())) >= outside() + 0.3;
    }

    /** One coordinate of a block, {@code row} blocks out and {@code right} to the right of that, from the middle of the junction. */
    private double place(int row, int right, int alongStep, int acrossStep) {
        return row * alongStep + right * acrossStep + aside;
    }

    /** A pole with signs from the top down, the lowest at {@code height} blocks; they face whoever drives in. */
    private void sign(Map<BlockPos, BlockState> result, Direction d, int row, int right, int height, RoadSign... signs) {
        BlockPos foot = new BlockPos(Mth.floor(piece.at().x) + row * d.getStepX() - right * d.getStepZ(), Mth.floor(piece.at().y + EPS),
                Mth.floor(piece.at().z) + row * d.getStepZ() + right * d.getStepX());
        int top = height + signs.length - 2;
        for (int y = 0; y <= top; y++) {
            result.put(foot.above(y), ModRegistry.POLE.get().defaultBlockState()
                    .setValue(PoleBlock.LINKS.get(Direction.DOWN), y == 0 ? PoleBlock.Link.SOLID : PoleBlock.Link.POLE)
                    .setValue(PoleBlock.LINKS.get(Direction.UP), y == top ? PoleBlock.Link.NONE : PoleBlock.Link.POLE));
        }
        for (int i = 0; i < signs.length; i++) {
            result.put(foot.above(top - i).relative(d), ModRegistry.ROAD_SIGN.get().defaultBlockState()
                    .setValue(PoleMountedBlock.FACING, d).setValue(PoleMountedBlock.ON_POLE, true).setValue(RoadSignBlock.SIGN, signs[i]));
        }
    }

    // ---------------------------------------------------------------- lines

    private RoadPaint.Spot spot(Direction d, double out) {
        return new RoadPaint.Spot(cx + d.getStepX() * out, cz + d.getStepZ() * out, -d.getStepZ(), d.getStepX());
    }

    /** One block of an arm, {@code row} blocks away from the middle; {@code offset} to the right when driving out. */
    private void block(RoadPaint paint, Direction d, int row, double offset, Marking.Pattern pattern, Marking.Color color, boolean mirrored) {
        double out = row + aside * (d.getStepX() + d.getStepZ());
        paint.lay(spot(d, out - 0.5), offset, 1, spot(d, out + 0.5), offset, 0, pattern, color, mirrored);
    }

    private void paintArm(RoadPaint paint, Direction d) {
        // The main road of a T-junction runs through.
        boolean through = piece.kind() == RoadPiece.Kind.TEE && d.getAxis() != piece.facing().getAxis();
        int start = through ? d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 0 : 1 : mouth + 1;
        int shoulder = preset.hardShoulder;
        boolean main = piece.kind() == RoadPiece.Kind.CROSSING && d.getAxis() == piece.facing().getAxis();
        start = Math.max(start, splitter + 1);
        for (int i = 0; i < width; i++) {
            RoadPreset.Strip strip = section.get(first + i);
            double offset = i + 0.5 - half;
            if (strip.part() != RoadPlan.Part.ROAD) {
                continue;
            }
            if (strip.line().isPresent() && i != shoulder && i != width - 1 - shoulder) { // the outer edges follow the corners
                for (int row = start; row <= reach(); row++) {
                    if (!(zebra && isZebra(row)) && (!strip.dashed() || preset.dashAt(row + 0.5))) {
                        block(paint, d, row, offset, strip.line().get().pattern(), strip.line().get().color(), strip.mirrored());
                    }
                }
            }
            // Drivers keep right: who comes in is on the left when looking out.
            boolean entry = preset.lanes == 1 || offset < 0;
            if (entry && !through && !main && arms.size() > 1 && i >= shoulder && i < width - shoulder) {
                block(paint, d, mouth, offset - flare(mouth), piece.kind() == RoadPiece.Kind.CROSSING ? Marking.Pattern.STOP_LINE : Marking.Pattern.WAIT_LINE, Marking.Color.WHITE, false);
            }
        }
        for (int row = mouth + ZEBRA; zebra && row < mouth + ZEBRA + ZEBRA_ROWS; row++) {
            for (double offset = -half - 0.5; offset <= half + 0.5; offset++) {
                if (Math.abs(offset) + 0.5 <= half + flare(row) + 0.3) {
                    block(paint, d, row, offset, Marking.Pattern.ZEBRA, Marking.Color.WHITE, false);
                }
            }
        }
    }

    private boolean isZebra(int row) {
        return row >= mouth + ZEBRA && row < mouth + ZEBRA + ZEBRA_ROWS;
    }

    private void paintEdges(RoadPaint paint, Marking.RollerSettings line) {
        for (Direction d : arms) {
            // Into the junction along the left edge and out again by the next arm.
            double out = reach() + 1;
            double side = half - preset.hardShoulder - 0.5;
            follow(paint, line, this::edge, out * d.getStepX() - side * d.getStepZ(), out * d.getStepZ() + side * d.getStepX(), preset.hardShoulder, Integer.MAX_VALUE);
        }
        if (island) {
            follow(paint, line, (x, z) -> inner - Math.hypot(x, z), inner + 0.5, 0, 0, Mth.ceil(2 * Math.PI * (inner + 0.5)));
        }
    }

    /** Draws a line at a fixed distance from the edge, which lies on the left, until it leaves the junction. */
    private void follow(RoadPaint paint, Marking.RollerSettings line, DoubleBinaryOperator edge, double x, double z, int distance, int cells) {
        RoadPaint.Spot last = null;
        double limit = reach() + 1.5;
        for (int cell = 0; cell <= Math.min(cells, 2000); cell++) {
            double rx = 0;
            double rz = 0;
            for (int i = 0; i < 4; i++) { // back to the right distance, then a quarter block ahead
                rx = (edge.applyAsDouble(x - 0.01, z) - edge.applyAsDouble(x + 0.01, z)) / 0.02;
                rz = (edge.applyAsDouble(x, z - 0.01) - edge.applyAsDouble(x, z + 0.01)) / 0.02;
                double length = Math.max(EPS, Math.hypot(rx, rz));
                rx /= length;
                rz /= length;
                double inset = distance == 0 ? RoadPaint.inset(line.pattern(), RoadPaint.skew(rx, rz)) : 0;
                double wrong = edge.applyAsDouble(x, z) + distance + 0.5 + inset;
                x += rx * wrong;
                z += rz * wrong;
                if (i < 3) {
                    x += rz * 0.25;
                    z -= rx * 0.25;
                }
            }
            RoadPaint.Spot now = new RoadPaint.Spot(cx + x, cz + z, rx, rz);
            if (last != null) {
                paint.lay(last, 0, 1, now, 0, 0, line.pattern(), line.color(), false);
            }
            last = now;
            if (Math.abs(x) > limit && onArm(x, 0) || Math.abs(z) > limit && onArm(0, z)) {
                return;
            }
            x += rz * 0.25;
            z -= rx * 0.25;
        }
    }

    private boolean onArm(double x, double z) {
        return arms.stream().anyMatch(d -> x * d.getStepX() + z * d.getStepZ() > 0);
    }
}
