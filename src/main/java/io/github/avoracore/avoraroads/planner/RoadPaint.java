// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.planner;

import io.github.avoracore.avoraroads.marking.Marking;
import io.github.avoracore.avoraroads.marking.Patch;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

/** Lays line textures along a path, free of the block grid, and cuts them into one {@link Patch} per block. */
public final class RoadPaint {
    /** Place on a path; {@code rx, rz} points to the right of the direction of travel. */
    record Spot(double x, double z, double rx, double rz) {}

    private final Long2ObjectMap<RoadPlan.Column> columns;

    RoadPaint(Long2ObjectMap<RoadPlan.Column> columns) {
        this.columns = columns;
    }

    /** First and last 1/32 of the texture across the road that has paint. Narrow lines touch fewer blocks that way. */
    public static int[] band(Marking.Pattern p) {
        return switch (p) {
            case BORDER_THIN, BORDER_THIN_DASHED -> new int[] {0, 3};
            case BORDER_THICK, BORDER_DOUBLE, BORDER_THICK_DASHED, EDGE_LINE, EDGE_DASHED -> new int[] {0, 7};
            case CONNECTING_DOUBLE, DOUBLE_LINE, DOUBLE_DASHED, SOLID_DASHED, CONNECTING_DOUBLE_DASHED, DOUBLE_HALF, DASHED_SOLID, CONNECTING_THICK,
                    THICK_LINE, THICK_DASHED, CONNECTING_THICK_DASHED, THICK_HALF, LINE_BLOCKS, SOLID_DASHED_THIN, DOUBLE_THIN_DASHED, DOUBLE_THIN,
                    CONNECTING_DOUBLE_THIN, DASHED_SOLID_THIN -> new int[] {10, 23};
            case CONNECTING_LINE, CONNECTING_DASHED, CENTER_LINE, DASHED_LINE, DASHED_LONG, LINE_HALF, CONNECTING_THIN, LINE_THIN, THIN_DASHED,
                    CONNECTING_THIN_DASHED, THIN_HALF -> new int[] {14, 19};
            default -> new int[] {0, 32};
        };
    }

    /**
     * How far an edge line moves into the road where the road runs at an angle. Its edge consists of whole blocks there,
     * and a line closer to it would have gaps. {@code skew} as in {@link #skew}.
     */
    static double inset(Marking.Pattern p, double skew) {
        return skew * Math.max(0, 0.72 - band(p)[0] / 32.0);
    }

    /** 0 = along the block grid, 1 = diagonal. */
    static double skew(double rx, double rz) {
        return Mth.clamp((Math.abs(rx) + Math.abs(rz) - 1) / 0.414, 0, 1);
    }

    /**
     * One length of a strip one block wide whose middle runs {@code offset} right of the path.
     *
     * @param v0 place in the texture at {@code a}, 1 = its lower end
     * @param v1 place in the texture at {@code b}
     * @param mirrored turned by half, for the right edge of the road
     */
    void lay(Spot a, double offsetA, double v0, Spot b, double offsetB, double v1, Marking.Pattern pattern, Marking.Color color, boolean mirrored) {
        int[] band = band(pattern);
        double from = (mirrored ? 32 - band[1] : band[0]) / 32.0;
        double to = (mirrored ? 32 - band[0] : band[1]) / 32.0;
        List<double[]> quad = new ArrayList<>();
        for (boolean far : new boolean[] {false, true}) {
            Spot s = far ? b : a;
            double v = far ? v1 : v0;
            for (double across : far ? new double[] {to, from} : new double[] {from, to}) {
                double d = (far ? offsetB : offsetA) - 0.5 + across;
                quad.add(new double[] {s.x + s.rx * d, s.z + s.rz * d, mirrored ? 1 - across : across, mirrored ? 1 - v : v});
            }
        }
        if (area(quad) > -1e-4) {
            return; // folded back in a curve tighter than the distance of the line
        }
        int minX = Mth.floor(quad.stream().mapToDouble(p -> p[0]).min().orElseThrow() + 1e-6);
        int maxX = Mth.floor(quad.stream().mapToDouble(p -> p[0]).max().orElseThrow() - 1e-6);
        int minZ = Mth.floor(quad.stream().mapToDouble(p -> p[1]).min().orElseThrow() + 1e-6);
        int maxZ = Mth.floor(quad.stream().mapToDouble(p -> p[1]).max().orElseThrow() - 1e-6);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                RoadPlan.Column column = columns.get(ChunkPos.pack(x, z));
                if (column == null || column.part != RoadPlan.Part.ROAD) {
                    continue;
                }
                List<double[]> piece = cut(cut(cut(cut(quad, 1, 0, x), -1, 0, -x - 1), 0, 1, z), 0, -1, -z - 1);
                if (piece.size() >= 3 && area(piece) < -1e-4) {
                    column.patches.add(patch(piece, x, z, pattern, color));
                }
            }
        }
    }

    /** Negative for corners in the order of {@link Patch}. */
    static double area(List<double[]> p) {
        double sum = 0;
        for (int i = 0; i < p.size(); i++) {
            double[] a = p.get(i);
            double[] b = p.get((i + 1) % p.size());
            sum += (a[0] - p.getFirst()[0]) * (b[1] - p.getFirst()[1]) - (b[0] - p.getFirst()[0]) * (a[1] - p.getFirst()[1]);
        }
        return sum / 2;
    }

    /** Keeps the part where {@code nx * x + nz * z >= limit} (Sutherland-Hodgman). Further numbers of a corner change along. */
    static List<double[]> cut(List<double[]> p, double nx, double nz, double limit) {
        List<double[]> result = new ArrayList<>();
        for (int i = 0; i < p.size(); i++) {
            double[] a = p.get(i);
            double[] b = p.get((i + 1) % p.size());
            double da = nx * a[0] + nz * a[1] - limit;
            double db = nx * b[0] + nz * b[1] - limit;
            if (da >= 0) {
                result.add(a);
            }
            if (da > 0 && db < 0 || da < 0 && db > 0) {
                double f = da / (da - db);
                double[] between = new double[a.length];
                for (int k = 0; k < a.length; k++) {
                    between[k] = Mth.lerp(f, a[k], b[k]);
                }
                result.add(between);
            }
        }
        return result;
    }

    private static Patch patch(List<double[]> piece, int x, int z, Marking.Pattern pattern, Marking.Color color) {
        List<Integer> corners = new ArrayList<>();
        for (double[] p : piece) {
            corners.add(unit(p[0] - x) << 16 | unit(p[1] - z));
            corners.add(unit(p[2]) << 16 | unit(p[3]));
        }
        return new Patch(pattern, color, List.copyOf(corners));
    }

    static int unit(double v) {
        return Mth.clamp((int) Math.round(v * Patch.UNIT), 0, Patch.UNIT);
    }
}
