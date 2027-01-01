// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.Surface;
import io.github.avoracore.avoraroads.planner.RoadHeights;
import io.github.avoracore.avoraroads.planner.RoadLength;
import io.github.avoracore.avoraroads.planner.RoadPiece;
import io.github.avoracore.avoraroads.planner.RoadPlan;
import io.github.avoracore.avoraroads.planner.RoadPlannerNetwork;
import io.github.avoracore.avoraroads.planner.RoadPreset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** Points, current preset and preview of the road planner. All of it lives on the client until "Build". */
final class RoadPlannerClient {
    private static final double REACH = 160;
    /** Blocks between crosshair and a point that still count as aiming at it. */
    private static final double AIM = 0.7;
    /** Ticks after which a pressed button counts as dragging, not as a click. */
    private static final int DRAG = 6;
    private static final int LINE = 0xFFFFD54A;
    private static final int POINT = 0xFF4CAF50;
    private static final int AIMED = 0xFFFFFFFF;
    private static final int ERROR = 0xFFE53935;

    static RoadPreset preset = RoadPreset.catalog().get("preset.avoraroads.city");
    /** File name of the preset the settings came from; empty before the first choice. */
    static String presetName = "";
    /** Translation key of the German road type the settings came from, or empty. */
    static String roadType = "preset.avoraroads.city";
    /** Point whose section the map shows and edits, or -1. */
    static int selected = -1;

    private static final List<Vec3> POINTS = new ArrayList<>();
    /** Points on the map in chunks that are not loaded: their height is a guess until they are. */
    private static final Set<Vec3> GUESSED = new HashSet<>();
    /** Places along the road whose ground was not loaded when the preview was made. */
    private static List<Vec3> unseen = List.of();
    private static final int REFRESH_TICKS = 100;
    private static int grabbed = -1;
    private static @Nullable RoadPlan plan;
    /** Ready-made part that follows the crosshair until it is built, or null. */
    private static RoadPiece.@Nullable Kind pieceKind;
    private static final Map<RoadPiece.Kind, Integer> PIECE_SIZES = new EnumMap<>(RoadPiece.Kind.class);
    private static @Nullable RoadPiece piece;
    private static @Nullable RoadPlan piecePlan;
    /** Open ends of what was built since joining the world; new roads and parts snap to them. */
    private static final List<RoadPlan.End> ENDS = new ArrayList<>();
    private static final int MAX_ENDS = 256;
    /** Blocks around an open end in which the crosshair snaps to it. */
    private static final double SNAP = 3;
    /** A road leaves an open end straight for this many blocks. */
    private static final double GUIDE = 6;
    private static List<Double> distances = List.of();
    private static @Nullable Level level;
    private static boolean useHeld;
    private static int heldTicks;
    /** The grabbed point was set by this press and stays where the button is released. */
    private static boolean fresh;
    private static boolean attackHeld;

    private RoadPlannerClient() {}

    static boolean holding(@Nullable LocalPlayer player) {
        return player != null && player.getMainHandItem().is(ModRegistry.ROAD_PLANNER.get());
    }

    static void click(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!holding(mc.player) || event.isPickBlock()) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        // The game repeats this event while the button is held down.
        if (event.isAttack()) {
            if (!attackHeld) {
                attackHeld = true;
                if (pieceKind != null) {
                    choose(null);
                } else {
                    remove(mc.player);
                }
            }
        } else if (!useHeld && event.getHand() == InteractionHand.MAIN_HAND) {
            useHeld = true;
            heldTicks = 0;
            fresh = false;
            if (mc.player.isSecondaryUseActive()) {
                mc.gui.setScreen(new RoadPlannerScreen());
            } else if (pieceKind != null) {
                buildPiece();
            } else {
                place(mc.player);
            }
        }
    }

    private static void place(LocalPlayer player) {
        int aimed = aimed(player);
        Vec3 target = target(player);
        if (grabbed >= 0) {
            grabbed = -1; // it has been following the crosshair
        } else if (aimed >= 0) {
            grabbed = aimed;
        } else if (target != null && POINTS.size() < RoadPlan.MAX_POINTS) {
            add(target);
        }
        changed();
    }

    /** The first point stays; every further one follows the crosshair while the button is held. */
    private static void add(Vec3 target) {
        POINTS.add(target);
        RoadPlan.End end = POINTS.size() == 1 ? endAt(target) : null;
        if (end != null) {
            POINTS.add(target.add(end.away().scale(GUIDE)));
            grabbed = -1;
            fresh = true;
            return;
        }
        fresh = true;
        grabbed = POINTS.size() > 1 ? POINTS.size() - 1 : -1;
    }

    private static void drag(LocalPlayer player) {
        heldTicks++;
        if (fresh && grabbed < 0 && !POINTS.isEmpty() && POINTS.size() < 3 && heldTicks >= DRAG) {
            Vec3 target = target(player);
            if (target != null && target.distanceTo(POINTS.getLast()) >= 2 && target.distanceTo(POINTS.getFirst()) >= 2) {
                add(target);
                changed();
            }
        }
    }

    private static void release() {
        useHeld = false;
        if (fresh || heldTicks >= DRAG) { // a short click on a point keeps it at the crosshair until the next click
            joinEnd();
            grabbed = -1;
        }
    }

    /** A road that was dragged to an open end arrives there straight. */
    private static void joinEnd() {
        int last = POINTS.size() - 1;
        RoadPlan.End end = grabbed == last && last > 0 && last < RoadPlan.MAX_POINTS - 1 ? endAt(POINTS.getLast()) : null;
        if (end != null && POINTS.get(last - 1).distanceTo(end.at()) > 2 * GUIDE) {
            POINTS.add(last, end.at().add(end.away().scale(GUIDE)));
            changed();
        }
    }

    private static RoadPlan.@Nullable End endAt(Vec3 point) {
        return ENDS.stream().filter(e -> e.at().distanceTo(point) < 0.01).findFirst().orElse(null);
    }

    private static RoadPlan.@Nullable End nearestEnd(Vec3 point) {
        RoadPlan.End best = null;
        for (RoadPlan.End e : ENDS) {
            if (e.at().distanceTo(point) < (best == null ? SNAP : best.at().distanceTo(point))) {
                best = e;
            }
        }
        return best;
    }

    private static void remember(RoadPlan built) {
        for (RoadPlan.End e : built.ends()) {
            if (!seen(e.at())) {
                continue; // the server may build it at another height
            }
            // Two ends at the same place have found each other.
            if (!ENDS.removeIf(other -> other.at().distanceTo(e.at()) < 1.5) && ENDS.size() < MAX_ENDS) {
                ENDS.add(e);
            }
        }
    }

    // ---------------------------------------------------------------- ready-made parts

    static RoadPiece.@Nullable Kind pieceKind() {
        return pieceKind;
    }

    static void choose(RoadPiece.@Nullable Kind kind) {
        pieceKind = kind;
        piece = null;
        piecePlan = null;
    }

    static int pieceSize(RoadPiece.Kind kind) {
        return PIECE_SIZES.getOrDefault(kind, kind.usual);
    }

    static void pieceSize(RoadPiece.Kind kind, int size) {
        PIECE_SIZES.put(kind, size);
        piece = null;
    }

    /** A curve with the heights of the ground below it, or a junction, which is level. */
    static RoadPlan planOf(RoadPiece p, boolean onGround) {
        if (p.kind().isJunction()) {
            return p.plan(preset);
        }
        List<Vec3> points = curve(p, onGround);
        return new RoadPlan(points, pieceRoad(), onGround ? RoadHeights.along(points, pieceRoad(), Minecraft.getInstance().level) : List.of());
    }

    /** A curve ends on the ground, too. */
    private static List<Vec3> curve(RoadPiece p, boolean onGround) {
        List<Vec3> points = p.points(preset);
        Vec3 last = points.getLast();
        if (onGround) {
            points.set(points.size() - 1, onGround(last));
        }
        return points;
    }

    /** The points of a curve are its exact shape already. */
    private static RoadPreset pieceRoad() {
        RoadPreset road = preset.copy();
        road.curveSmooth = 1;
        return road;
    }

    private static void movePiece(LocalPlayer player) {
        Vec3 target = target(player);
        if (target == null) {
            return;
        }
        Direction facing = player.getDirection();
        RoadPlan.End end = endAt(target);
        if (end != null) {
            Direction away = Direction.getApproximateNearest(end.away());
            if (away.getUnitVec3().dot(end.away()) > 0.999) {
                facing = away;
                int steps = pieceKind.isJunction() ? 1 + new RoadPiece(pieceKind, target, facing, pieceSize(pieceKind)).reach(preset) : 1;
                target = target.add(away.getUnitVec3().scale(steps));
            }
        }
        RoadPiece now = new RoadPiece(pieceKind, target, facing, pieceSize(pieceKind));
        if (!now.equals(piece)) {
            piece = now;
            piecePlan = planOf(now, true);
        }
    }

    private static void buildPiece() {
        if (piece == null) {
            return;
        }
        boolean junction = piece.kind().isJunction();
        List<Vec3> points = junction ? List.of() : curve(piece, true);
        send(points, pieceRoad(), junction ? Optional.of(piece) : Optional.empty());
        remember(piecePlan);
        choose(null);
    }

    private static void remove(LocalPlayer player) {
        int aimed = grabbed >= 0 ? grabbed : aimed(player);
        if (!POINTS.isEmpty()) {
            POINTS.remove(aimed >= 0 ? aimed : POINTS.size() - 1);
        }
        grabbed = -1;
        changed();
    }

    static void clear() {
        POINTS.clear();
        GUESSED.clear();
        grabbed = -1;
        selected = -1;
        changed();
    }

    /** What the preview shows. */
    static @Nullable RoadPlan plan() {
        return pieceKind != null ? piecePlan : plan;
    }

    static List<Vec3> points() {
        return POINTS;
    }

    /** Distance of every point from the start, or empty without a valid road. */
    static List<Double> distances() {
        return distances.size() == POINTS.size() ? distances : List.of();
    }

    /** @return false if not all of them fit */
    static boolean addPoints(List<Vec3> added) {
        int room = Math.min(added.size(), RoadPlan.MAX_POINTS - POINTS.size());
        POINTS.addAll(added.subList(0, room));
        selected = -1; // the length field shows the whole road
        changed();
        return room == added.size();
    }

    static void movePoint(int index, Vec3 to) {
        if (!to.equals(POINTS.get(index))) {
            POINTS.set(index, to);
            changed();
        }
    }

    static void removePoint(int index) {
        POINTS.remove(index);
        selected = -1;
        changed();
    }

    /** Length of the section before the selected point, or of the whole road. */
    static double length() {
        List<Double> at = distances();
        return at.isEmpty() ? 0 : selected > 0 ? at.get(selected) - at.get(selected - 1) : at.getLast();
    }

    static void setLength(double target) {
        if (distances().isEmpty()) {
            return;
        }
        List<Vec3> result = selected > 0 ? RoadLength.section(POINTS, preset.curveSmooth, selected, target) : RoadLength.total(POINTS, preset.curveSmooth, target);
        POINTS.clear();
        result.forEach(p -> POINTS.add(onGround(p)));
        changed();
    }

    /** Puts a point on the ground. Where no chunk is loaded it keeps its height until the ground is known. */
    static Vec3 onGround(Vec3 p) {
        double top = RoadHeights.ground(Minecraft.getInstance().level, p.x, p.z);
        if (Double.isNaN(top)) {
            GUESSED.add(p);
            return p;
        }
        return new Vec3(p.x, top, p.z);
    }

    private static boolean seen(Vec3 p) {
        return RoadHeights.loaded(Minecraft.getInstance().level, Mth.floor(p.x) >> 4, Mth.floor(p.z) >> 4);
    }

    static boolean canBuild() {
        return plan != null;
    }

    static void build() {
        send(List.copyOf(POINTS), preset.copy(), Optional.empty());
        remember(plan);
    }

    private static void send(List<Vec3> points, RoadPreset road, Optional<RoadPiece> junction) {
        List<Integer> guessed = IntStream.range(0, points.size()).filter(i -> GUESSED.contains(points.get(i))).boxed().toList();
        ClientPacketDistributor.sendToServer(new RoadPlannerNetwork.Build(points, guessed, road, junction));
    }

    static void undo() {
        ENDS.clear(); // some of them are gone, and which ones only the server knows
        ClientPacketDistributor.sendToServer(new RoadPlannerNetwork.Undo());
    }

    /** Call after every change of points or preset. */
    static void changed() {
        refresh();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            player.sendOverlayMessage(info());
        }
    }

    private static void refresh() {
        POINTS.replaceAll(p -> GUESSED.contains(p) ? onGround(p) : p);
        boolean valid = RoadPlan.valid(POINTS);
        selected = selected < POINTS.size() ? selected : -1;
        unseen = valid ? RoadPlan.profilePoints(POINTS, preset.curveSmooth).stream().filter(p -> !seen(p)).toList() : List.of();
        piece = null; // drawn again with the new settings
        distances = valid ? RoadPlan.distances(POINTS, preset.curveSmooth) : List.of();
        plan = valid ? new RoadPlan(POINTS, preset, RoadHeights.along(POINTS, preset, Minecraft.getInstance().level)) : null;
    }

    /** One line about the points set so far. */
    static Component info() {
        return plan != null ? Component.translatable("message.avoraroads.planner.length", POINTS.size(), Math.round(plan.length()))
                : POINTS.size() < RoadPlan.MIN_POINTS ? Component.translatable("message.avoraroads.planner.points", POINTS.size())
                : Component.translatable("message.avoraroads.planner.invalid", RoadPlan.MIN_POINTS, RoadPlan.MAX_LENGTH);
    }

    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (useHeld && !mc.options.keyUse.isDown()) {
            release();
        }
        attackHeld &= mc.options.keyAttack.isDown();
        if (mc.level != level) { // other world or dimension
            level = mc.level;
            POINTS.clear();
            GUESSED.clear();
            unseen = List.of();
            ENDS.clear();
            choose(null);
            grabbed = -1;
            selected = -1;
            plan = null;
            distances = List.of();
        }
        if (mc.level == null || !holding(mc.player)) {
            return;
        }
        if (pieceKind != null && mc.gui.screen() == null) {
            movePiece(mc.player);
        }
        if (useHeld && pieceKind == null && mc.gui.screen() == null) {
            drag(mc.player);
        }
        if (grabbed >= 0 && mc.gui.screen() == null) {
            Vec3 target = target(mc.player);
            if (target != null && !target.equals(POINTS.get(grabbed))) {
                POINTS.set(grabbed, target);
                changed();
            }
        }
        if (mc.level.getGameTime() % REFRESH_TICKS == 0 && unseen.stream().anyMatch(RoadPlannerClient::seen)) {
            refresh(); // more of the ground is known now
        }
        draw(mc.player);
    }

    /** Ground the player looks at: middle of the block, height of its surface. */
    private static @Nullable Vec3 target(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(REACH)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS) {
            return null;
        }
        BlockPos pos = hit.getBlockPos();
        Vec3 at = new Vec3(pos.getX() + 0.5, pos.getY() + RoadHeights.surface(player.level(), pos), pos.getZ() + 0.5);
        RoadPlan.End end = nearestEnd(at);
        return end == null ? at : end.at();
    }

    /** Index of the point under the crosshair, or -1. */
    private static int aimed(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        int best = -1;
        double nearest = REACH;
        for (int i = 0; i < POINTS.size(); i++) {
            Vec3 to = POINTS.get(i).subtract(eye);
            double along = to.dot(look);
            // Far points look tiny, so the tolerance grows with the distance.
            if (along > 0 && along < nearest && to.subtract(look.scale(along)).length() < Math.max(AIM, along * 0.02)) {
                nearest = along;
                best = i;
            }
        }
        return best;
    }

    private static void draw(LocalPlayer player) {
        for (RoadPlan.End e : ENDS) {
            if (e.at().distanceTo(player.position()) < REACH) {
                Gizmos.arrow(e.at().add(0, 0.5, 0), e.at().add(e.away().scale(3)).add(0, 0.5, 0), LINE).setAlwaysOnTop();
            }
        }
        if (pieceKind != null) {
            return;
        }
        int aimed = grabbed >= 0 ? grabbed : aimed(player);
        for (int i = 0; i < POINTS.size(); i++) {
            Gizmos.cuboid(AABB.ofSize(POINTS.get(i), 0.5, 0.5, 0.5), GizmoStyle.strokeAndFill(i == aimed ? AIMED : POINT, 3, 0x604CAF50)).setAlwaysOnTop();
        }
        if (plan == null) {
            for (int i = 1; i < POINTS.size(); i++) {
                Gizmos.line(POINTS.get(i - 1), POINTS.get(i), ERROR).setAlwaysOnTop();
            }
            return;
        }
        double half = preset.roadWidth() / 2.0;
        for (double offset : new double[] {-half, half}) {
            List<Vec3> line = plan.line(offset);
            for (int i = 1; i < line.size(); i++) {
                Gizmos.line(line.get(i - 1), line.get(i), LINE).setAlwaysOnTop();
            }
        }
    }

    static int color(RoadPlan.Column c) {
        if (!c.patches.isEmpty()) {
            return 0xD0000000 | c.patches.getFirst().color().argb & 0xFFFFFF;
        }
        return switch (c.part) {
            case ROAD -> 0xB0000000 | preset.surface.mapColor.col & 0xFFFFFF;
            case CURB -> 0xC0E0E0E0;
            case SIDEWALK -> 0xB0A8A8A8;
            case CYCLE_PATH -> 0xB0000000 | Surface.RED_ASPHALT.mapColor.col & 0xFFFFFF;
            case SHOULDER, MEDIAN -> 0xB06FA04A;
            case PAVING -> 0xB0908C86;
            case RIM -> 0xC0E0E0E0;
        };
    }
}
