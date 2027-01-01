// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.block;

import io.github.avoracore.avoraroads.marking.Marking;
import io.github.avoracore.avoraroads.marking.MarkingBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jspecify.annotations.Nullable;

/**
 * A road surface 1..16 pixels high (see {@link LayeredBlock}).
 * {@code marked=true} gives the block a {@link MarkingBlockEntity}; unmarked blocks have none.
 */
public class RoadSurfaceBlock extends LayeredBlock implements EntityBlock {
    public static final BooleanProperty MARKED = BooleanProperty.create("marked");

    public RoadSurfaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(MARKED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MARKED);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(MARKED) ? new MarkingBlockEntity(pos, state) : null;
    }

    /**
     * Paints {@code pattern}/{@code color} onto the surface at {@code pos}. Painting the same
     * pattern and colour again turns it a quarter clockwise. Server side only.
     *
     * @param rotation rotation for a fresh marking (0 = pattern points north)
     * @return false if there is no surface at {@code pos}
     */
    public static boolean paint(Level level, BlockPos pos, Marking.Pattern pattern, Marking.Color color, int rotation) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof RoadSurfaceBlock)) {
            return false;
        }
        if (!state.getValue(MARKED)) {
            level.setBlock(pos, state.setValue(MARKED, true), Block.UPDATE_ALL);
        }
        if (!(level.getBlockEntity(pos) instanceof MarkingBlockEntity be)) {
            return false;
        }
        Marking current = be.getMarking();
        be.setMarking(current != null && current.pattern() == pattern && current.color() == color
                ? current.rotated()
                : new Marking(pattern, color, rotation));
        return true;
    }

    /** Removes the marking at {@code pos}, if any. Server side only. */
    public static boolean erase(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof RoadSurfaceBlock) || !state.getValue(MARKED)) {
            return false;
        }
        if (level.getBlockEntity(pos) instanceof MarkingBlockEntity be && be.clearMarking()) {
            return true; // the edge of a road stays
        }
        level.setBlock(pos, state.setValue(MARKED, false), Block.UPDATE_ALL);
        level.removeBlockEntity(pos);
        return true;
    }

    /** Rotation for a fresh marking so the pattern points the way the player looks. */
    public static int rotationFor(Direction facing) {
        return (facing.get2DDataValue() + 2) & 3;
    }
}
