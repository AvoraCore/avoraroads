// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.planner;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Gives a planned road or one of its sections an exact length. */
public final class RoadLength {
    private RoadLength() {}

    /** Stretches the section that ends at point {@code end}; everything behind it moves along. */
    public static List<Vec3> section(List<Vec3> points, int smooth, int end, double target) {
        List<Vec3> result = new ArrayList<>(points);
        // Moving a point bends the curve a little, so approach the length in steps. A smoothed curve may stay a few tenths off.
        for (int round = 0; round < 12; round++) {
            List<Double> at = RoadPlan.distances(result, smooth);
            if (at.size() != result.size()) {
                return points; // points on top of each other have no section
            }
            double missing = target - (at.get(end) - at.get(end - 1));
            if (Math.abs(missing) < 0.05) {
                break;
            }
            Vec3 from = result.get(end - 1);
            Vec3 along = new Vec3(result.get(end).x - from.x, 0, result.get(end).z - from.z);
            double straight = along.length();
            Vec3 move = along.scale((Math.max(1, straight + missing) - straight) / straight);
            for (int i = end; i < result.size(); i++) {
                result.set(i, result.get(i).add(move));
            }
        }
        return result;
    }

    /** Cuts the road off or extends its last section. */
    public static List<Vec3> total(List<Vec3> points, int smooth, double target) {
        List<Double> at = RoadPlan.distances(points, smooth);
        if (at.size() != points.size()) {
            return points;
        }
        double length = Mth.clamp(target, 2, RoadPlan.MAX_LENGTH);
        List<Vec3> result = new ArrayList<>(points);
        if (length < at.getLast()) {
            Vec3 cut = RoadPlan.pointAt(points, smooth, length);
            while (result.size() > 1 && at.get(result.size() - 1) > length - 1) {
                result.removeLast();
            }
            result.add(cut);
        }
        int last = result.size() - 1;
        // Stretching the last section also bends the one before it, so look at the whole road again.
        for (int round = 0; round < 8; round++) {
            List<Double> now = RoadPlan.distances(result, smooth);
            if (now.size() != result.size()) {
                return points;
            }
            result = section(result, smooth, last, length - now.get(last - 1));
        }
        return result;
    }
}
