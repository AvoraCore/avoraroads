// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.planner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

/**
 * A ready-made part with the cross-section of a preset. Junctions lie around {@code at}, curves start there; {@code facing} is the
 * direction in which one drives into the part.
 */
public record RoadPiece(Kind kind, Vec3 at, Direction facing, int size) {
    /** {@code size} is the outer radius of a circle, the radius of the corners of a crossing or the radius of a curve. */
    public enum Kind implements StringRepresentable {
        ROUNDABOUT(14, 40, 18), ROUNDABOUT_TEE(14, 40, 18), CROSSING(2, 20, 6),
        TEE(2, 20, 6), TURNING_CIRCLE(8, 30, 12), S_CURVE(12, 80, 25),
        CURVE_LEFT(12, 80, 25), CURVE_RIGHT(12, 80, 25), HAIRPIN_LEFT(12, 40, 16),
        HALF_LEFT(12, 120, 30), HALF_RIGHT(12, 120, 30), HAIRPIN_RIGHT(12, 40, 16);

        public final int min;
        public final int max;
        public final int usual;

        Kind(int min, int max, int usual) {
            this.min = min;
            this.max = max;
            this.usual = usual;
        }

        public boolean isJunction() {
            return ordinal() <= TURNING_CIRCLE.ordinal();
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Straight blocks before and behind a curve, so that roads join it without a bend. */
    private static final int LEAD = 4;
    public static final Codec<RoadPiece> CODEC = RecordCodecBuilder.<RoadPiece>create(i -> i.group(
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(RoadPiece::kind),
            Vec3.CODEC.fieldOf("at").forGetter(RoadPiece::at),
            Direction.CODEC.fieldOf("facing").forGetter(RoadPiece::facing),
            Codec.intRange(0, 120).fieldOf("size").forGetter(RoadPiece::size)).apply(i, RoadPiece::new));
    public static final StreamCodec<ByteBuf, RoadPiece> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** Packets may contain anything. */
    public boolean valid() {
        return facing.getAxis().isHorizontal() && size >= kind.min && size <= kind.max && RoadPlan.valid(List.of(at, at.add(9, 0, 0)));
    }

    /** Junctions only; a curve is an ordinary road through {@link #points}. */
    public RoadPlan plan(RoadPreset preset) {
        return new RoadPlan(this, preset);
    }

    /** Blocks from the middle of a junction to the end of its arms. */
    public int reach(RoadPreset preset) {
        return new RoadJunction(this, preset, preset.section(), null).reach();
    }

    /** Points of a curve. */
    public List<Vec3> points(RoadPreset preset) {
        int radius = Math.max(size, preset.section().size() / 2 + 2);
        List<Vec3> result = new ArrayList<>(List.of(at));
        double[] pose = {at.x + LEAD * facing.getStepX(), at.z + LEAD * facing.getStepZ(), Math.atan2(facing.getStepZ(), facing.getStepX())};
        result.add(new Vec3(pose[0], at.y, pose[1]));
        switch (kind) {
            case CURVE_LEFT -> arc(result, pose, radius, -90);
            case CURVE_RIGHT -> arc(result, pose, radius, 90);
            case HALF_LEFT -> arc(result, pose, radius, -45);
            case HALF_RIGHT -> arc(result, pose, radius, 45);
            case HAIRPIN_LEFT -> arc(result, pose, radius, -180);
            case HAIRPIN_RIGHT -> arc(result, pose, radius, 180);
            case S_CURVE -> {
                arc(result, pose, radius, 45);
                arc(result, pose, radius, -45);
            }
            default -> throw new IllegalStateException(kind + " is no curve");
        }
        result.add(new Vec3(pose[0] + LEAD * Math.cos(pose[2]), at.y, pose[1] + LEAD * Math.sin(pose[2])));
        return result;
    }

    /** {@code pose}: x, z and angle where the arc starts, and afterwards where it ends. Positive degrees turn right. */
    private static void arc(List<Vec3> points, double[] pose, double radius, int degrees) {
        double side = Math.signum(degrees) * radius;
        double x = pose[0] - side * Math.sin(pose[2]);
        double z = pose[1] + side * Math.cos(pose[2]);
        double start = pose[2];
        int steps = Math.abs(degrees) / 15;
        for (int i = 1; i <= steps; i++) {
            pose[2] = start + Math.toRadians((double) degrees * i / steps);
            pose[0] = x + side * Math.sin(pose[2]);
            pose[1] = z - side * Math.cos(pose[2]);
            points.add(new Vec3(pose[0], points.getFirst().y, pose[1]));
        }
    }
}
