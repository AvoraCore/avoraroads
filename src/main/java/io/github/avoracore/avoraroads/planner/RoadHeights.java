// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.planner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Evens out the heights along a road, so that the slope changes slowly instead of copying every bump of the ground. */
public final class RoadHeights {
    /** Keeps both ends where they are. */
    private static final double FIXED = 1e9;

    private RoadHeights() {}

    /**
     * Heights along the road: the ground, or without a slope limit straight from point to point; both evened out.
     * The preview and the server both use this. Only the server has all chunks, so it has the last word.
     */
    public static List<Float> along(List<Vec3> points, RoadPreset preset, Level world) {
        List<Vec3> line = RoadPlan.profilePoints(points, preset.curveSmooth);
        double[] raw = new double[line.size()];
        for (int i = 0; i < raw.length; i++) {
            double top = preset.maxGrade == 0 ? Double.NaN : ground(world, line.get(i).x, line.get(i).z);
            raw[i] = Double.isNaN(top) ? line.get(i).y : top;
        }
        raw[0] = points.getFirst().y;
        raw[raw.length - 1] = points.getLast().y;
        return even(raw, steepest(line, preset.maxGrade, preset.section().size() / 2.0), preset.slopeSmooth, preset.fullBlocks);
    }

    /** {@code Level#hasChunk} is always true on the client. */
    public static boolean loaded(Level world, int chunkX, int chunkZ) {
        return world.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) != null;
    }

    /** Height of the ground without trees and plants, NaN where no chunk is loaded. */
    public static double ground(Level world, double atX, double atZ) {
        int x = Mth.floor(atX);
        int z = Mth.floor(atZ);
        if (!loaded(world, x >> 4, z >> 4)) {
            return Double.NaN;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        while (pos.getY() > world.getMinY() && (world.getBlockState(pos).is(BlockTags.LOGS) || world.getBlockState(pos).is(BlockTags.LEAVES)
                || surface(world, pos) == 0)) {
            pos.move(Direction.DOWN);
        }
        return pos.getY() + surface(world, pos);
    }

    /** Height of the surface inside its block, 0 if one could not stand there. */
    public static double surface(Level world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (!state.getFluidState().isEmpty()) {
            return 1;
        }
        VoxelShape shape = state.getCollisionShape(world, pos);
        return shape.isEmpty() ? 0 : Math.min(1, shape.max(Direction.Axis.Y));
    }

    /**
     * @param raw heights every {@link RoadPlan#PROFILE_STEP} blocks
     * @param steepest limit for every piece between two of them, see {@link #steepest}
     * @param smooth 0 = as they are, {@link RoadPreset#MAX_SMOOTH} = almost one even slope from start to end
     * @param fullBlocks lay level stretches at the height of whole blocks
     */
    public static List<Float> even(double[] raw, double[] steepest, int smooth, boolean fullBlocks) {
        double reach = smooth == 0 ? 0 : 0.5 * Math.pow(1.6, smooth - 1);
        double[] heights = limit(smooth(raw, reach), steepest);
        // The limit leaves kinks: smooth them too, and limit again because that may steepen the road a little.
        heights = ramps(limit(smooth(heights, reach), steepest), steepest, fullBlocks);
        List<Float> result = new ArrayList<>();
        for (double y : heights) {
            result.add((float) y);
        }
        return result;
    }

    /** Pixels up or down from one sample to the next. Each divides its 8 blocks evenly: one step every 8, 4, 2 or 1 blocks. */
    private static final int[] SLOPES = {-8, -4, -2, -1, 0, 1, 2, 4, 8};
    /** Pixels a ramp may lie above or below the smooth line. */
    private static final int WINDOW = 64;
    /** Prices in squared pixels of distance per sample: every change of slope, each grade of it, and a level stretch beside the block grid. */
    private static final double CHANGE = 10000;
    private static final double KINK = 100;
    private static final double OFF_GRID = 100;

    /**
     * Steepest slope of every piece between two samples in pixels, one of {@link #SLOPES}.
     * On the inner side of a bend the way is shorter, so the road has to climb less there to keep steps of one pixel.
     */
    public static double[] steepest(List<Vec3> line, int maxGrade, double halfWidth) {
        double[] result = new double[line.size() - 1];
        for (int i = 0; i < result.length; i++) {
            if (maxGrade == 0) {
                result[i] = Double.POSITIVE_INFINITY;
                continue;
            }
            double wanted = maxGrade * 0.16 * RoadPlan.PROFILE_STEP;
            double inside = 1 - Math.max(turn(line, i), turn(line, i + 1)) / RoadPlan.PROFILE_STEP * halfWidth;
            // In the tightest bends a few higher steps are better than a road that misses its end.
            double bend = inside > 0.99 ? 8 : inside >= 0.5 ? 4 : 2;
            result[i] = Math.min(bend, wanted >= 6 ? 8 : wanted >= 3 ? 4 : wanted >= 1.5 ? 2 : 1);
        }
        return result;
    }

    /** Change of direction at a point in radians. */
    private static double turn(List<Vec3> line, int i) {
        if (i == 0 || i == line.size() - 1) {
            return 0;
        }
        Vec3 in = line.get(i).subtract(line.get(i - 1)).multiply(1, 0, 1);
        Vec3 out = line.get(i + 1).subtract(line.get(i)).multiply(1, 0, 1);
        return in.length() < 1 || out.length() < 1 ? 0 : Math.acos(Mth.clamp(in.normalize().dot(out.normalize()), -1, 1));
    }

    /** Height of the steps in pixels that a road with this slope (pixels per block) needs. Divides a block, so layers never leave a gap. */
    static int step(double slope) {
        int step = 1;
        while (step < 16 && slope > step + 0.01) {
            step *= 2;
        }
        return step;
    }

    /**
     * Replaces the smooth line by few ramps, each with one slope of {@link #SLOPES}: all steps are equally high and equally far apart.
     * Finds the cheapest sequence of slopes, going through the samples and keeping the best way to every height and slope.
     */
    private static double[] ramps(double[] y, double[] steepest, boolean fullBlocks) {
        int n = y.length;
        double most = 0;
        for (int i = 1; i < n; i++) {
            most = Math.max(most, Math.abs(y[i] - y[i - 1]) * 16 / RoadPlan.PROFILE_STEP);
        }
        int unit = step(most);
        long[] base = new long[n]; // heights below count in units, relative to this
        for (int i = 0; i < n; i++) {
            base[i] = Math.round(y[i] * 16 / unit);
        }
        int kinds = SLOPES.length;
        int width = 2 * WINDOW + 1;
        byte[][][] from = new byte[n][kinds][width];
        double[][] cost = new double[kinds][width];
        for (double[] row : cost) {
            Arrays.fill(row, Double.POSITIVE_INFINITY);
            row[WINDOW] = 0;
        }
        for (int i = 1; i < n; i++) {
            double[][] next = new double[kinds][width];
            for (int s = 0; s < kinds; s++) {
                Arrays.fill(next[s], Double.POSITIVE_INFINITY);
                if (Math.abs(SLOPES[s]) * unit > steepest[i - 1]) {
                    continue;
                }
                for (int w = 0; w < width; w++) {
                    long height = base[i] + w - WINDOW;
                    long before = height - SLOPES[s] - base[i - 1] + WINDOW;
                    if (before < 0 || before >= width) {
                        continue;
                    }
                    for (int p = 0; p < kinds; p++) {
                        double c = cost[p][(int) before] + (p == s || i == 1 ? 0 : CHANGE + KINK * Math.abs(p - s));
                        if (c < next[s][w]) {
                            next[s][w] = c;
                            from[i][s][w] = (byte) p;
                        }
                    }
                    double off = height * unit - y[i] * 16;
                    // The end joins what is there.
                    next[s][w] += off * off * (i == n - 1 ? 1e6 : 1) + (SLOPES[s] == 0 && fullBlocks && height * unit % 16 != 0 ? OFF_GRID : 0);
                }
            }
            cost = next;
        }
        int slope = 0;
        int at = 0;
        for (int s = 0; s < kinds; s++) {
            for (int w = 0; w < width; w++) {
                if (cost[s][w] < cost[slope][at]) {
                    slope = s;
                    at = w;
                }
            }
        }
        if (cost[slope][at] == Double.POSITIVE_INFINITY) {
            return y; // steeper than one block per block
        }
        double[] result = new double[n];
        long height = base[n - 1] + at - WINDOW;
        for (int i = n - 1; i > 0; i--) {
            result[i] = height * unit / 16.0;
            int before = from[i][slope][(int) (height - base[i]) + WINDOW];
            height -= SLOPES[slope];
            slope = before;
        }
        result[0] = height * unit / 16.0;
        return result;
    }

    /**
     * Smoothing spline: the line with the smallest sum of (distance to raw)^2 + weight * (change of slope)^2.
     * Solves its five-diagonal system by elimination; it is symmetric and positive, so no pivoting is needed.
     * Bends shorter than about six times {@code reach} samples disappear. The first and last value stay.
     */
    static double[] smooth(double[] raw, double reach) {
        int n = raw.length;
        if (reach == 0 || n < 3) {
            return raw.clone();
        }
        double weight = Math.pow(reach, 4);
        double[][] a = new double[n][3]; // a[i][k] = entry (i, i + k)
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            a[i][0] = i == 0 || i == n - 1 ? FIXED : 1;
            y[i] = a[i][0] * raw[i];
        }
        double[] bend = {1, -2, 1};
        for (int i = 0; i + 2 < n; i++) {
            for (int r = 0; r < 3; r++) {
                for (int c = r; c < 3; c++) {
                    a[i + r][c - r] += weight * bend[r] * bend[c];
                }
            }
        }
        for (int i = 0; i < n; i++) {
            double[] row = a[i].clone();
            for (int k = 1; k < 3 && i + k < n; k++) {
                double f = row[k] / row[0];
                for (int c = k; c < 3; c++) {
                    a[i + k][c - k] -= f * row[c];
                }
                y[i + k] -= f * y[i];
            }
        }
        for (int i = n - 1; i >= 0; i--) {
            for (int k = 1; k < 3 && i + k < n; k++) {
                y[i] -= a[i][k] * y[i + k];
            }
            y[i] /= a[i][0];
        }
        return y;
    }

    /** The start keeps its height; the end gives way if it is too high or too low for the slope. */
    private static double[] limit(double[] y, double[] steepest) {
        for (int i = y.length - 2; i > 0; i--) {
            y[i] = Mth.clamp(y[i], y[i + 1] - steepest[i] / 16, y[i + 1] + steepest[i] / 16);
        }
        for (int i = 1; i < y.length; i++) {
            y[i] = Mth.clamp(y[i], y[i - 1] - steepest[i - 1] / 16, y[i - 1] + steepest[i - 1] / 16);
        }
        return y;
    }
}
