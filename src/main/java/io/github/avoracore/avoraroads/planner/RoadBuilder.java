// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.planner;

import com.mojang.logging.LogUtils;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.CurbBlock;
import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.MastLampBlock;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import io.github.avoracore.avoraroads.block.SidewalkBlock;
import io.github.avoracore.avoraroads.marking.MarkingBlockEntity;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Builds planned roads a few columns per tick and takes them back. Server thread only. */
public final class RoadBuilder {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int COLUMNS_PER_TICK = 256;
    private static final int CHANGES_PER_TICK = 4096;
    /** Milliseconds without a single new chunk after which a job gives up. */
    private static final long PATIENCE = 60_000;
    /** Loads chunks without mobs or machines running in them, and lets go by itself one second after the last request. */
    private static final TicketType TICKET = TicketType.PLAYER_SPAWN;
    /** shortcut: undo lives in memory only and is gone after a server restart; save it with the world if that hurts. */
    private static final int MAX_UNDO = 5;
    /** Nothing around the road reacts: no drops, no falling torches, no spilled chests. Undo stays exact that way. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
            | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    private static final Deque<Job> JOBS = new ArrayDeque<>();
    private static final Map<UUID, Deque<Built>> UNDO = new HashMap<>();

    /** One changed block. {@code placed} tells undo whether somebody has changed it again since. */
    private record Change(BlockPos pos, BlockState before, @Nullable CompoundTag data, Block placed) {}

    private record Built(ServerLevel level, List<Change> changes) {}

    private abstract static class Job {
        final ServerPlayer player;
        final Built built;
        /** shortcut: a job keeps all its chunks loaded until it ends, about 500 for the longest road; load them in turns if MAX_LENGTH grows. */
        private final LongSet chunks = new LongOpenHashSet();
        private int loaded = -1;
        private int ticks;
        private long progress;

        Job(ServerPlayer player, Built built) {
            this.player = player;
            this.built = built;
        }

        /** Does one tick of work, with all chunks loaded. @return true when finished */
        abstract boolean step();

        /** The job touches this block column. Its neighbours join up with it, so they have to be there as well. */
        final void need(int x, int z) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    chunks.add(ChunkPos.pack((x >> 4) + dx, (z >> 4) + dz));
                }
            }
        }

        /** Requests the chunks again, without waiting for them. @return true if all are there */
        final boolean ready() {
            ServerChunkCache source = built.level.getChunkSource();
            int now = 0;
            for (long key : chunks) {
                ChunkPos chunk = ChunkPos.unpack(key);
                source.addTicketWithRadius(TICKET, chunk, 0);
                now += source.getChunkNow(chunk.x(), chunk.z()) != null ? 1 : 0;
            }
            if (now == chunks.size()) {
                return true;
            }
            if (now != loaded) {
                loaded = now;
                progress = Util.getMillis();
            } else if (Util.getMillis() - progress > PATIENCE) {
                throw new IllegalStateException("Only " + now + " of " + chunks.size() + " chunks could be loaded");
            }
            if (ticks++ % 20 == 10) { // not worth a message if it takes less than half a second
                tell(player, "loading", 100 * now / chunks.size());
            }
            return false;
        }

        /** Loads the chunks at once. The server stands still meanwhile. */
        final void load() {
            for (long key : chunks) {
                built.level.getChunk(ChunkPos.getX(key), ChunkPos.getZ(key));
            }
        }

        final void remember() {
            if (built.changes.isEmpty()) {
                return;
            }
            Deque<Built> history = UNDO.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>());
            history.add(built);
            if (history.size() > MAX_UNDO) {
                history.removeFirst();
            }
        }
    }

    private RoadBuilder() {}

    public static boolean mayBuild(Player player) {
        return player.mayBuild() && (player.isCreative() || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
    }

    /** Ground at the height of the road, for the blocks through which its edge runs; null where there is none. */
    public static @Nullable BlockState ground(BlockGetter level, BlockPos pos, int height) {
        if (level.getBlockEntity(pos) instanceof MarkingBlockEntity be && be.getGround() != null) {
            return be.getGround(); // the road is there already
        }
        BlockState state = level.getBlockState(pos);
        BlockPos at = pos;
        if (!state.isFaceSturdy(level, pos, Direction.UP) && !(state.getBlock() instanceof LayeredBlock) && height <= LayeredBlock.MAX_HEIGHT / 2) {
            at = pos.below(); // a thin layer on the ground looks better with its colour than with steps
            state = level.getBlockState(at);
        }
        if (!state.isFaceSturdy(level, at, Direction.UP) && !(state.getBlock() instanceof LayeredBlock) || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS)) {
            return null;
        }
        // In a cutting the top layer of the ground is gone, but grass grows again.
        return state.is(Blocks.DIRT) ? Blocks.GRASS_BLOCK.defaultBlockState() : state.getBlock() instanceof LayeredBlock ? state.getBlock().defaultBlockState() : state;
    }

    public static void build(ServerPlayer player, List<Vec3> points, List<Integer> guessed, RoadPreset preset, Optional<RoadPiece> piece) {
        if (!ready(player)) {
            return;
        }
        if (piece.isPresent() ? !piece.get().valid() || !piece.get().kind().isJunction() : !RoadPlan.valid(points)) {
            tell(player, "invalid", RoadPlan.MIN_POINTS, RoadPlan.MAX_LENGTH);
            return;
        }
        JOBS.add(new BuildJob(player, new Built(player.level(), new ArrayList<>()), points, guessed, preset, piece));
    }

    public static void undo(ServerPlayer player) {
        if (!ready(player)) {
            return;
        }
        Deque<Built> history = UNDO.get(player.getUUID());
        if (history == null || history.isEmpty()) {
            tell(player, "nothing_to_undo");
            return;
        }
        JOBS.add(new UndoJob(player, history.removeLast()));
    }

    private static boolean ready(ServerPlayer player) {
        if (!mayBuild(player)) {
            tell(player, "not_allowed");
            return false;
        }
        if (JOBS.stream().anyMatch(j -> j.player.getUUID().equals(player.getUUID()))) {
            tell(player, "busy");
            return false;
        }
        return true;
    }

    private static void tell(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("message.avoraroads.planner." + key, args));
    }

    public static void tick(ServerTickEvent.Post event) {
        runJobs(false);
    }

    /** No half roads in the saved world. */
    public static void stopping(ServerStoppingEvent event) {
        while (!JOBS.isEmpty()) {
            runJobs(true);
        }
    }

    public static void stopped(ServerStoppedEvent event) {
        JOBS.clear();
        UNDO.clear();
    }

    /** One job works per tick. Those that wait for their chunks do not hold up the others. */
    private static void runJobs(boolean stopping) {
        for (Job job : List.copyOf(JOBS)) {
            boolean worked = true;
            boolean done = true;
            try {
                if (stopping) {
                    job.load();
                }
                worked = job.ready();
                done = worked && job.step();
            } catch (RuntimeException e) {
                // One broken block must not take the server down; what was built so far can still be undone.
                LOGGER.error("Road job of {} stopped", job.player.getGameProfile().name(), e);
                job.remember();
                tell(job.player, "failed");
            }
            if (done) {
                JOBS.remove(job);
            }
            if (worked) {
                return;
            }
        }
    }

    private static class BuildJob extends Job {
        private final List<Vec3> points;
        private final List<Integer> guessed;
        private final RoadPreset preset;
        private final Optional<RoadPiece> piece;
        /** Null until the ground below the road is loaded and its heights are known. */
        private @Nullable RoadPlan plan;
        private List<RoadPlan.Column> columns = List.of();
        private int next;

        BuildJob(ServerPlayer player, Built built, List<Vec3> points, List<Integer> guessed, RoadPreset preset, Optional<RoadPiece> piece) {
            super(player, built);
            this.points = new ArrayList<>(points);
            this.guessed = guessed;
            this.preset = preset;
            this.piece = piece;
            need(piece.isPresent() ? piece.get().plan(preset) : new RoadPlan(points, preset, List.of()));
        }

        private void need(RoadPlan plan) {
            plan.columns().forEach(c -> need(c.x, c.z));
        }

        private RoadPlan plan() {
            if (piece.isPresent()) {
                return piece.get().plan(preset);
            }
            for (int i = 0; i < points.size(); i++) {
                Vec3 p = points.get(i);
                if (guessed.contains(i)) {
                    points.set(i, new Vec3(p.x, RoadHeights.ground(built.level, p.x, p.z), p.z));
                }
            }
            return new RoadPlan(points, preset, RoadHeights.along(points, preset, built.level));
        }

        @Override
        boolean step() {
            if (plan == null) {
                plan = plan();
                columns = List.copyOf(plan.columns());
                need(plan); // other heights bend a curve a little
                tell(player, "building", columns.size());
                return false;
            }
            for (int i = 0; i < COLUMNS_PER_TICK && next < columns.size(); i++) {
                lay(columns.get(next++));
            }
            if (next < columns.size()) {
                return false;
            }
            // After all ground is there: lamps look for the ground they light.
            plan.decoration().forEach(this::set);
            connect(built);
            remember();
            tell(player, "done", Math.round(plan.length()), built.changes.size());
            return true;
        }

        private void lay(RoadPlan.Column c) {
            BlockPos pos = new BlockPos(c.x, c.y(), c.z);
            BlockState ground = ground(built.level, pos, c.height());
            BlockState surface = plan.surface(c, ground);
            if (surface == null && c.deco == null) {
                return;
            }
            for (int i = preset.clear; i >= 1; i--) {
                set(pos.above(i), Blocks.AIR.defaultBlockState());
            }
            if (surface == null) {
                return;
            }
            set(pos, surface);
            if (surface.getValueOrElse(RoadSurfaceBlock.MARKED, false) && built.level.getBlockEntity(pos) instanceof MarkingBlockEntity be) {
                be.setRoad(c.patches, plan.covers(c, ground), ground);
            }
            for (int i = 1; i <= preset.fill + 1; i++) {
                BlockState below = built.level.getBlockState(pos.below(i));
                boolean grass = below.is(Blocks.GRASS_BLOCK);
                // Covered grass dies anyway; changing it here lets undo bring it back.
                if (grass || i <= preset.fill && (below.isAir() || below.canBeReplaced())) {
                    set(pos.below(i), Blocks.DIRT.defaultBlockState());
                }
                if (grass || !below.isAir() && !below.canBeReplaced()) {
                    break;
                }
            }
        }

        private void set(BlockPos pos, BlockState state) {
            ServerLevel level = built.level;
            BlockState before = level.getBlockState(pos);
            if (before == state && !before.hasBlockEntity() || level.isOutsideBuildHeight(pos) || !level.mayInteract(player, pos)) {
                return;
            }
            BlockEntity be = level.getBlockEntity(pos);
            built.changes.add(new Change(pos, before, be == null ? null : be.saveWithoutMetadata(level.registryAccess()), state.getBlock()));
            place(level, pos, before, state);
        }
    }

    private static class UndoJob extends Job {
        private int next;
        private int kept;

        UndoJob(ServerPlayer player, Built built) {
            super(player, built);
            next = built.changes.size();
            built.changes.forEach(c -> need(c.pos.getX(), c.pos.getZ()));
        }

        @Override
        boolean step() {
            for (int i = 0; i < CHANGES_PER_TICK && next > 0; i++) {
                restore(built.changes.get(--next));
            }
            if (next > 0) {
                return false;
            }
            connect(built);
            tell(player, kept == 0 ? "undone" : "undone_partly", kept);
            return true;
        }

        private void restore(Change c) {
            ServerLevel level = built.level;
            BlockState now = level.getBlockState(c.pos);
            // Lamp light and grass spreading over an embankment are not somebody's work.
            boolean grown = c.placed == Blocks.AIR && now.is(ModRegistry.LIGHT_POOL.get()) || c.placed == Blocks.DIRT && now.is(Blocks.GRASS_BLOCK);
            if (!now.is(c.placed) && !grown) {
                kept++; // somebody built here since
                return;
            }
            place(level, c.pos, now, c.before);
            BlockEntity be = c.data == null ? null : level.getBlockEntity(c.pos);
            if (be != null) {
                try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(be.problemPath(), LOGGER)) {
                    be.loadWithComponents(TagValueInput.create(problems, level.registryAccess(), c.data));
                }
                be.setChanged();
                level.sendBlockUpdated(c.pos, c.before, c.before, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState before, BlockState state) {
        if (before.hasBlockEntity()) {
            level.removeBlockEntity(pos); // the same block would keep its old data
        }
        // A removed mast lamp switches off its light on the ground only with a neighbour update.
        level.setBlock(pos, state, before.getBlock() instanceof MastLampBlock ? FLAGS | Block.UPDATE_NEIGHBORS : FLAGS);
    }

    /** Curbs, sidewalks and rails on and next to the changed blocks join up with what is there now. */
    private static void connect(Built built) {
        for (Change c : built.changes) {
            join(built.level, c.pos);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                join(built.level, c.pos.relative(d));
            }
        }
    }

    private static void join(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof CurbBlock || block instanceof SidewalkBlock
                || block instanceof FenceBlock && BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(AvoraRoads.MODID)) {
            level.setBlock(pos, Block.updateFromNeighbourShapes(state, level, pos), FLAGS);
        }
    }
}
