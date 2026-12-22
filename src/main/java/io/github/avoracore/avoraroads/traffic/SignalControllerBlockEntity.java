// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import io.github.avoracore.avoraroads.block.Nbt;
import io.github.avoracore.avoraroads.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Drives the signals it has linked. Cycle: main axis go, caution, all stop, cross axis go, caution,
 * all stop. In timed mode every phase has its time; in triggered mode the main axis stays green until a
 * player or vehicle waits at a cross-axis signal. Signals are linked with the scan button (radius set
 * in the GUI) and automatically on first placement.
 */
public class SignalControllerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int VERTICAL = 8;
    public static final int MAX_RADIUS = 32;
    /** How far from a cross-axis signal a waiting player or vehicle is detected, in blocks. */
    public static final int TRIGGER_RANGE = 6;
    /** Menu data: 0 main axis (0 = north-south, 1 = east-west), 1 mode (0 timed, 1 triggered), 2 green s,
     *  3 caution s, 4 all-stop s, 5 radius, 6 linked count, 7 phase. */
    public static final int DATA_COUNT = 8;
    /** Button ids: 0 axis, 1 mode, 2/3 green -/+, 4/5 caution -/+, 6/7 all-stop -/+, 8/9 radius -/+, 10 scan. */
    public static final int BUTTONS = 11;

    private int mainAxis;
    private int mode;
    private int greenSeconds = 10;
    private int cautionSeconds = 3;
    private int stopSeconds = 1;
    private int radius = 16;
    private final List<BlockPos> linked = new ArrayList<>();
    private boolean scanned;
    private int phase;
    private int timer;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> mainAxis;
                case 1 -> mode;
                case 2 -> greenSeconds;
                case 3 -> cautionSeconds;
                case 4 -> stopSeconds;
                case 5 -> radius;
                case 6 -> linked.size();
                default -> phase;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public SignalControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.SIGNAL_CONTROLLER_BE.get(), pos, state);
    }

    public int phase() {
        return phase;
    }

    public List<BlockPos> linked() {
        return linked;
    }

    private Direction.Axis main() {
        return mainAxis == 0 ? Direction.Axis.Z : Direction.Axis.X;
    }

    private Direction.Axis cross() {
        return mainAxis == 0 ? Direction.Axis.X : Direction.Axis.Z;
    }

    private int phaseTicks() {
        return 20 * switch (phase % 3) {
            case 0 -> greenSeconds;
            case 1 -> cautionSeconds;
            default -> stopSeconds;
        };
    }

    public void serverTick() {
        if (!scanned) {
            scan();
        }
        if (timer == 0) {
            apply(false); // first tick after load or placement
        }
        timer++;
        if (timer < phaseTicks()) {
            return;
        }
        boolean onDemand = mode == 1 && phase == 0; // looks for waiting traffic twice a second, not every tick
        if (!onDemand || timer % 10 == 0 && crossTrafficWaiting()) {
            phase = (phase + 1) % 6;
            timer = 1;
            apply(false);
            setChanged();
        }
    }

    /** Light for a signal facing along {@code axis} in the current phase. */
    public TrafficSignalBlock.Light lightFor(Direction.Axis axis) {
        Direction.Axis green = phase < 3 ? main() : cross();
        int step = phase % 3;
        if (axis != green || step == 2) {
            return TrafficSignalBlock.Light.STOP;
        }
        return step == 0 ? TrafficSignalBlock.Light.GO : TrafficSignalBlock.Light.CAUTION;
    }

    /** A player or vehicle near a car signal of the cross axis asks for green. */
    boolean crossTrafficWaiting() {
        if (level == null) {
            return false;
        }
        for (BlockPos p : linked) {
            if (!level.isLoaded(p)) {
                continue;
            }
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof TrafficSignalBlock signal && !signal.pedestrian
                    && state.getValue(PoleMountedBlock.FACING).getAxis() == cross()
                    && !level.getEntities((Entity) null, new AABB(p).inflate(TRIGGER_RANGE),
                            e -> e instanceof VehicleEntity || e instanceof Player player && !player.isSpectator()).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Links every signal within the radius, replacing the previous links. Skips unloaded chunks and sections without signals. */
    public void scan() {
        if (level == null) {
            return;
        }
        apply(true);
        linked.clear();
        BoundingBox box = BoundingBox.fromCorners(worldPosition.offset(-radius, -VERTICAL, -radius), worldPosition.offset(radius, VERTICAL, radius));
        SectionPos.betweenClosedStream(box.minX() >> 4, box.minY() >> 4, box.minZ() >> 4, box.maxX() >> 4, box.maxY() >> 4, box.maxZ() >> 4).forEach(s -> {
            LevelChunk chunk = level.getChunkSource().getChunkNow(s.x(), s.z());
            int index = level.getSectionIndexFromSectionY(s.y());
            if (chunk == null || index < 0 || index >= chunk.getSectionsCount()
                    || !chunk.getSection(index).maybeHas(b -> b.getBlock() instanceof TrafficSignalBlock)) {
                return;
            }
            s.blocksInside().filter(p -> box.isInside(p) && chunk.getBlockState(p).getBlock() instanceof TrafficSignalBlock)
                    .forEach(p -> linked.add(p.immutable()));
        });
        scanned = true;
        timer = 0;
        setChanged();
    }

    /** Sets every linked signal; {@code unlink} returns them to their unlinked state. Missing signals are dropped. */
    void apply(boolean unlink) {
        if (level == null) {
            return;
        }
        linked.removeIf(p -> level.isLoaded(p) && !(level.getBlockState(p).getBlock() instanceof TrafficSignalBlock));
        for (BlockPos p : linked) {
            if (!level.isLoaded(p)) {
                continue;
            }
            BlockState state = level.getBlockState(p);
            TrafficSignalBlock.Light light = unlink ? TrafficSignalBlock.Light.UNLINKED : lightFor(state.getValue(PoleMountedBlock.FACING).getAxis());
            if (state.getValue(TrafficSignalBlock.LIGHT) != light) {
                level.setBlock(p, state.setValue(TrafficSignalBlock.LIGHT, light), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Button press from the menu; the id range is checked by the menu. */
    public void onButton(int id) {
        switch (id) {
            case 0 -> mainAxis ^= 1;
            case 1 -> mode ^= 1;
            case 2, 3 -> greenSeconds = Mth.clamp(greenSeconds + (id == 2 ? -1 : 1), 1, 120);
            case 4, 5 -> cautionSeconds = Mth.clamp(cautionSeconds + (id == 4 ? -1 : 1), 1, 30);
            case 6, 7 -> stopSeconds = Mth.clamp(stopSeconds + (id == 6 ? -1 : 1), 0, 30);
            case 8, 9 -> radius = Mth.clamp(radius + (id == 8 ? -4 : 4), 4, MAX_RADIUS);
            case 10 -> scan();
            default -> {}
        }
        if (id <= 1) {
            phase = 0; // restart the cycle so the new main axis gets green first
            timer = 0;
        }
        setChanged();
    }

    /** Called just before the block goes away. */
    void release() {
        apply(true);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.avoraroads.signal_controller");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SignalControllerMenu(id, this, data);
    }

    @Override
    protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
        super.saveAdditional(output, registries);
        output.putInt("phase", phase);
        output.putInt("main_axis", mainAxis);
        output.putInt("mode", mode);
        output.putInt("green", greenSeconds);
        output.putInt("caution", cautionSeconds);
        output.putInt("stop", stopSeconds);
        output.putInt("radius", radius);
        output.putBoolean("scanned", scanned);
        Nbt.store(output, "linked", BlockPos.CODEC.listOf(), List.copyOf(linked));
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        phase = Math.floorMod(Nbt.getIntOr(input, "phase", 0), 6);
        mainAxis = Nbt.getIntOr(input, "main_axis", 0) & 1;
        mode = Nbt.getIntOr(input, "mode", 0) & 1;
        greenSeconds = Mth.clamp(Nbt.getIntOr(input, "green", 10), 1, 120);
        cautionSeconds = Mth.clamp(Nbt.getIntOr(input, "caution", 3), 1, 30);
        stopSeconds = Mth.clamp(Nbt.getIntOr(input, "stop", 1), 0, 30);
        radius = Mth.clamp(Nbt.getIntOr(input, "radius", 16), 4, MAX_RADIUS);
        scanned = Nbt.getBooleanOr(input, "scanned", false);
        linked.clear();
        Nbt.read(input, "linked", BlockPos.CODEC.listOf()).ifPresent(linked::addAll);
    }
}
