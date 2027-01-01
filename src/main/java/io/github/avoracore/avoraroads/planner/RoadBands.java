// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.planner;

import io.github.avoracore.avoraroads.marking.Patch;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What lies beside what, by the distance from a line: cuts the tops of blocks where one thing meets another at an angle. */
final class RoadBands {
    static final double FAR = 1e9;
    /** Stone rim of a sidewalk, 2 pixels as on the sidewalk block itself. */
    private static final double RIM = 0.125;
    private static final double EPS = 1e-3;
    static final List<double[]> BLOCK = List.of(new double[] {-0.5, -0.5}, new double[] {-0.5, 0.5}, new double[] {0.5, 0.5}, new double[] {0.5, -0.5});

    /** {@code part} null: the ground beside the road. */
    private record Band(double from, double to, RoadPlan.@Nullable Part part) {}

    /** Piece of the top of a block, in the form of {@link io.github.avoracore.avoraroads.marking.Cover}. */
    record Area(RoadPlan.@Nullable Part part, List<Integer> corners) {}

    private final List<Band> bands = new ArrayList<>();

    /** Goes on up to {@code to}; equal neighbours become one. */
    RoadBands add(double to, RoadPlan.@Nullable Part part) {
        double from = bands.isEmpty() ? -FAR : bands.getLast().to;
        if (!bands.isEmpty() && bands.getLast().part == part) {
            from = bands.removeLast().from;
        }
        bands.add(new Band(from, to, part));
        return this;
    }

    RoadPlan.@Nullable Part at(double value) {
        return bands.stream().filter(b -> value < b.to).findFirst().orElse(bands.getLast()).part;
    }

    /**
     * The pieces of one block, none if all of it is the same.
     *
     * @param value distance at the middle of the block; it grows by {@code gx, gz} per block
     * @param shape the block or a part of it, around its middle
     */
    List<Area> cut(double value, double gx, double gz, List<double[]> shape) {
        double reach = (Math.abs(gx) + Math.abs(gz)) / 2;
        List<Area> result = new ArrayList<>();
        for (int i = 0; i < bands.size(); i++) {
            Band b = bands.get(i);
            if (shape == BLOCK && value - reach >= b.from - EPS && value + reach <= b.to + EPS) {
                return List.of();
            }
            if (value + reach <= b.from || value - reach >= b.to) {
                continue;
            }
            double from = b.from;
            double to = b.to;
            if (b.part == RoadPlan.Part.SIDEWALK) {
                if (i > 0 && bands.get(i - 1).part != RoadPlan.Part.CURB) {
                    add(result, RoadPlan.Part.RIM, from - value, from + RIM - value, gx, gz, shape);
                    from += RIM;
                }
                if (i + 1 < bands.size() && bands.get(i + 1).part != RoadPlan.Part.CURB) {
                    add(result, RoadPlan.Part.RIM, to - RIM - value, to - value, gx, gz, shape);
                    to -= RIM;
                }
            }
            add(result, b.part, from - value, to - value, gx, gz, shape);
        }
        return result;
    }

    /** Cells per side of a block for {@link RoadPreset.Rounding#SLIGHT}. */
    private static final int CELLS = 2;

    /** The same pieces in steps of half a block. Thin rims would come and go in such steps and become sidewalk. */
    static List<Area> coarse(List<Area> exact) {
        if (exact.isEmpty()) {
            return exact;
        }
        int cell = Patch.UNIT / CELLS;
        List<Area> result = new ArrayList<>();
        List<int[]> open = new ArrayList<>(); // rectangles that reach down to the current row: x0, x1, z0, part
        for (int row = 0; row <= CELLS; row++) {
            List<int[]> runs = new ArrayList<>();
            for (int x = 0; row < CELLS && x < CELLS; x++) {
                int part = partAt(exact, x * cell + cell / 2, row * cell + cell / 2);
                if (!runs.isEmpty() && runs.getLast()[3] == part) {
                    runs.getLast()[1]++;
                } else {
                    runs.add(new int[] {x, x + 1, row, part});
                }
            }
            List<int[]> next = new ArrayList<>();
            for (int[] run : runs) {
                next.add(open.stream().filter(o -> o[0] == run[0] && o[1] == run[1] && o[3] == run[3]).findFirst().orElse(run));
            }
            for (int[] o : open) {
                if (!next.contains(o)) {
                    int west = o[0] * cell << 16;
                    int east = o[1] * cell << 16;
                    result.add(new Area(o[3] < 0 ? null : RoadPlan.Part.values()[o[3]], List.of(west | o[2] * cell, west | row * cell, east | row * cell, east | o[2] * cell)));
                }
            }
            open = next;
        }
        return result;
    }

    /** Ordinal of the part at a place in the block, -1 for the ground. */
    private static int partAt(List<Area> areas, int x, int z) {
        Area best = null;
        double deepest = -FAR;
        for (Area a : areas) {
            double inside = FAR;
            for (int i = 0; i < a.corners.size(); i++) {
                int p = a.corners.get(i);
                int q = a.corners.get((i + 1) % a.corners.size());
                double dx = (q >> 16) - (p >> 16);
                double dz = (q & 0xFFFF) - (p & 0xFFFF);
                double length = Math.hypot(dx, dz);
                if (length > 0) {
                    inside = Math.min(inside, (dz * (x - (p >> 16)) - dx * (z - (p & 0xFFFF))) / length);
                }
            }
            if (inside > deepest) {
                deepest = inside;
                best = a;
            }
        }
        return best.part == null ? -1 : (best.part == RoadPlan.Part.RIM ? RoadPlan.Part.SIDEWALK : best.part).ordinal();
    }

    private static void add(List<Area> result, RoadPlan.@Nullable Part part, double from, double to, double gx, double gz, List<double[]> shape) {
        List<double[]> p = RoadPaint.cut(RoadPaint.cut(shape, gx, gz, from), -gx, -gz, -to);
        if (p.size() >= 3 && RoadPaint.area(p) < -1e-5) {
            result.add(new Area(part, p.stream().map(c -> RoadPaint.unit(c[0] + 0.5) << 16 | RoadPaint.unit(c[1] + 0.5)).toList()));
        }
    }
}
