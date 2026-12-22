// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A part hung on the side of a pole or block: its back touches the block it was placed against and its front
 * faces {@code facing}. Placed on the floor it faces the player. In front of a pole it moves back until it touches the pole.
 */
public abstract class PoleMountedBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** The block behind is a pole. */
    public static final BooleanProperty ON_POLE = BooleanProperty.create("on_pole");
    /** Pixels between the block edge and the side of the pole. */
    public static final int POLE_GAP = 7;
    private final VoxelShape[] shapes = new VoxelShape[8];

    /** Pixels: {@code width} centred, from {@code bottom} to {@code top}, {@code depth} measured from the back edge. */
    protected PoleMountedBlock(Properties properties, double width, double bottom, double top, double depth) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(ON_POLE, false));
        double x0 = 8 - width / 2;
        double x1 = 8 + width / 2;
        for (int i = 0; i < 8; i += 4) {
            double z0 = i == 0 ? 0 : -POLE_GAP;
            double z1 = z0 + depth;
            shapes[i + Direction.SOUTH.get2DDataValue()] = Block.box(x0, bottom, z0, x1, top, z1);
            shapes[i + Direction.NORTH.get2DDataValue()] = Block.box(x0, bottom, 16 - z1, x1, top, 16 - z0);
            shapes[i + Direction.EAST.get2DDataValue()] = Block.box(z0, bottom, x0, z1, top, x1);
            shapes[i + Direction.WEST.get2DDataValue()] = Block.box(16 - z1, bottom, x0, 16 - z0, top, x1);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ON_POLE);
    }

    private static boolean poleBehind(LevelReader level, BlockPos pos, Direction facing) {
        return level.getBlockState(pos.relative(facing.getOpposite())).getBlock() instanceof PoleBlock;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing).setValue(ON_POLE, poleBehind(context.getLevel(), context.getClickedPos(), facing));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return dir == state.getValue(FACING).getOpposite() ? state.setValue(ON_POLE, neighbour.getBlock() instanceof PoleBlock) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(FACING).get2DDataValue() + (state.getValue(ON_POLE) ? 4 : 0)];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
