// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.block;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A decoration block with a fixed, centred shape (bollard, lamp, post). With a dynamic shape it sinks onto thin ground. */
public class DecoBlock extends Block {
    private final VoxelShape shape;

    public DecoBlock(Properties properties, VoxelShape shape) {
        super(properties);
        this.shape = shape;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return onGround(shape, level, pos);
    }

    /** How far (in blocks) the ground below stays under its full height; 0 unless it covers the whole block. */
    public static float drop(BlockGetter level, BlockPos pos) {
        double top = fullTop(level, pos.below());
        return top == 0 ? 0 : (float) Math.max(0, 1 - top);
    }

    /** Height (in blocks) of a block that covers its whole square, otherwise 0. */
    static double fullTop(BlockGetter level, BlockPos pos) {
        VoxelShape ground = level.getBlockState(pos).getShape(level, pos);
        boolean wide = !ground.isEmpty() && ground.min(Direction.Axis.X) <= 0 && ground.max(Direction.Axis.X) >= 1
                && ground.min(Direction.Axis.Z) <= 0 && ground.max(Direction.Axis.Z) >= 1;
        return wide ? ground.max(Direction.Axis.Y) : 0;
    }

    /** The shape for every horizontal direction, given the one for north. */
    static Map<Direction, VoxelShape> rotateHorizontal(VoxelShape north) {
        Map<Direction, VoxelShape> shapes = new java.util.EnumMap<>(Direction.class);
        VoxelShape shape = north;
        for (Direction d : new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            shapes.put(d, shape);
            VoxelShape next = Shapes.empty();
            for (net.minecraft.world.phys.AABB b : shape.toAabbs()) {
                next = Shapes.or(next, Shapes.box(1 - b.maxZ, b.minY, b.minX, 1 - b.minZ, b.maxY, b.maxX));
            }
            shape = next;
        }
        return shapes;
    }

    VoxelShape onGround(VoxelShape shape, BlockGetter level, BlockPos pos) {
        float drop = hasDynamicShape() ? drop(level, pos) : 0;
        return drop == 0 ? shape : shape.move(0, -drop, 0);
    }

    /** Same, plus a horizontal {@code facing} towards the player (delineator reflectors face traffic). */
    public static class Directional extends DecoBlock {
        private final Map<Direction, VoxelShape> shapes;
        public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

        /** {@code shape} is the one for facing north. */
        public Directional(Properties properties, VoxelShape shape) {
            super(properties, shape);
            shapes = rotateHorizontal(shape);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return onGround(shapes.get(state.getValue(FACING)), level, pos);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
}
