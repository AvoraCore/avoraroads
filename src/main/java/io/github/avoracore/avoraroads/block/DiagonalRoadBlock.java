// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.block;

import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A road block split diagonally. Looking along {@code facing}, the left half copies look and height
 * of the left neighbour, the right half those of the right neighbour (read once, on placement).
 * {@code height} holds the taller half for the collision shape.
 */
public class DiagonalRoadBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape[] SHAPES = new VoxelShape[LayeredBlock.MAX_HEIGHT + 1];

    static {
        for (int h = 1; h <= LayeredBlock.MAX_HEIGHT; h++) {
            SHAPES[h] = Block.box(0, 0, 0, 16, h, 16);
        }
    }

    public DiagonalRoadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LayeredBlock.HEIGHT, LayeredBlock.MAX_HEIGHT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LayeredBlock.HEIGHT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide()) {
            adopt(level, pos);
        }
    }

    /** Copies both halves from the neighbours. A missing side copies the other side; none: full asphalt. */
    public static void adopt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(level.getBlockEntity(pos) instanceof DiagonalRoadBlockEntity be)) {
            return;
        }
        Direction facing = state.getValue(FACING);
        DiagonalRoadBlockEntity.Half left = halfOf(level, pos.relative(facing.getCounterClockWise()));
        DiagonalRoadBlockEntity.Half right = halfOf(level, pos.relative(facing.getClockWise()));
        if (left == null) {
            left = right != null ? right : DiagonalRoadBlockEntity.Half.asphalt();
        }
        if (right == null) {
            right = left;
        }
        be.setHalves(left, right);
        level.setBlock(pos, state.setValue(LayeredBlock.HEIGHT, Math.max(left.height(), right.height())), Block.UPDATE_ALL);
    }

    /** Road surfaces and every other solid block that covers its whole square (grass, stone, slabs, paths). */
    private static DiagonalRoadBlockEntity.@Nullable Half halfOf(Level level, BlockPos pos) {
        BlockState neighbour = level.getBlockState(pos);
        for (var e : ModRegistry.SURFACES.entrySet()) {
            if (neighbour.is(e.getValue().get())) {
                return DiagonalRoadBlockEntity.Half.of(e.getKey(), neighbour.getValue(LayeredBlock.HEIGHT));
            }
        }
        int height = Math.min(LayeredBlock.MAX_HEIGHT, (int) Math.round(DecoBlock.fullTop(level, pos) * 16));
        return height < 1 || !neighbour.canOcclude() || neighbour.hasBlockEntity() ? null : new DiagonalRoadBlockEntity.Half(neighbour, height);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(LayeredBlock.HEIGHT)];
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DiagonalRoadBlockEntity(pos, state);
    }
}
