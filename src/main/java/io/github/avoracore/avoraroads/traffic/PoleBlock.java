// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Pole that joins other poles as arms and shows a mounting plate on solid blocks; signals and signs come to the pole by themselves. */
public class PoleBlock extends Block {
    public enum Link implements StringRepresentable {
        NONE, POLE, SOLID;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Map<Direction, EnumProperty<Link>> LINKS = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) {
            LINKS.put(d, EnumProperty.create(d.getSerializedName(), Link.class));
        }
    }

    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    public PoleBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (EnumProperty<Link> p : LINKS.values()) {
            state = state.setValue(p, Link.NONE);
        }
        registerDefaultState(state);
        for (BlockState s : stateDefinition.getPossibleStates()) {
            VoxelShape shape = Block.box(7, 7, 7, 9, 9, 9);
            for (Direction d : Direction.values()) {
                if (s.getValue(LINKS.get(d)) != Link.NONE) {
                    shape = Shapes.or(shape, Block.box(7 + 7 * Math.min(d.getStepX(), 0), 7 + 7 * Math.min(d.getStepY(), 0), 7 + 7 * Math.min(d.getStepZ(), 0),
                            9 + 7 * Math.max(d.getStepX(), 0), 9 + 7 * Math.max(d.getStepY(), 0), 9 + 7 * Math.max(d.getStepZ(), 0)));
                }
            }
            shapes.put(s, shape);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        LINKS.values().forEach(builder::add);
    }

    private static Link linkTo(LevelReader level, BlockPos pos, Direction dir) {
        BlockPos other = pos.relative(dir);
        BlockState state = level.getBlockState(other);
        if (state.getBlock() instanceof PoleBlock) {
            return Link.POLE;
        }
        return state.isFaceSturdy(level, other, dir.getOpposite()) ? Link.SOLID : Link.NONE;
    }

    private BlockState withLinks(BlockState state, LevelReader level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            state = state.setValue(LINKS.get(d), linkTo(level, pos, d));
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withLinks(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return state.setValue(LINKS.get(dir), linkTo(level, pos, dir));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }
}
