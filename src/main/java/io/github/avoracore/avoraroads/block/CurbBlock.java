// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.block;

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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;

/**
 * Full-height curb with a bevelled edge. {@code facing} points to the road side.
 * Neighbouring curbs at right angles turn it into an inner or outer corner.
 */
public class CurbBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Shape> SHAPE = EnumProperty.create("shape", Shape.class);

    /** LEFT corners lie between {@code facing} and its counter-clockwise side, RIGHT ones on the clockwise side. */
    public enum Shape implements StringRepresentable {
        STRAIGHT, INNER_LEFT, INNER_RIGHT, OUTER_LEFT, OUTER_RIGHT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public enum Type {
        CONCRETE("concrete_curb", "Concrete Curb", "Betonbordstein", "avoraroads:block/curb_stone", Surface.CURB_STONE),
        GRANITE("granite_curb", "Granite Curb", "Granitbordstein", "minecraft:block/polished_granite", Surface.GRANITE);

        public final String id;
        public final String nameEn;
        public final String nameDe;
        public final String texture;
        /** The same stone as a flat layer; planned roads use it, because it is level with the road on every slope. */
        public final Surface flat;

        Type(String id, String nameEn, String nameDe, String texture, Surface flat) {
            this.id = id;
            this.nameEn = nameEn;
            this.nameDe = nameDe;
            this.texture = texture;
            this.flat = flat;
        }
    }

    public CurbBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SHAPE, Shape.STRAIGHT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // The player usually stands on the road looking at the sidewalk: the road is behind them.
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return state.setValue(SHAPE, shapeFor(state.getValue(FACING), context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return direction.getAxis().isHorizontal() ? state.setValue(SHAPE, shapeFor(state.getValue(FACING), level, pos)) : state;
    }

    /** Outer corner: a curb behind us turned sideways. Inner corner: a curb in front of us turned sideways. */
    static Shape shapeFor(Direction facing, BlockGetter level, BlockPos pos) {
        Direction back = curbFacing(level.getBlockState(pos.relative(facing.getOpposite())));
        if (back == facing.getCounterClockWise()) {
            return Shape.OUTER_LEFT;
        }
        if (back == facing.getClockWise()) {
            return Shape.OUTER_RIGHT;
        }
        Direction front = curbFacing(level.getBlockState(pos.relative(facing)));
        if (front == facing.getCounterClockWise()) {
            return Shape.INNER_LEFT;
        }
        if (front == facing.getClockWise()) {
            return Shape.INNER_RIGHT;
        }
        return Shape.STRAIGHT;
    }

    private static Direction curbFacing(BlockState state) {
        return state.getBlock() instanceof CurbBlock ? state.getValue(FACING) : null;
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
