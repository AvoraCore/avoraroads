// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.block;

import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A block 1..16 pixels high (road surfaces, sidewalks). Placing the same block on its top face
 * adds the item's height while the sum fits; otherwise the item places a new block above.
 */
public class LayeredBlock extends Block {
    public static final int MAX_HEIGHT = 16;
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 1, MAX_HEIGHT);
    private static final VoxelShape[] SHAPES = new VoxelShape[MAX_HEIGHT + 1];

    static {
        for (int h = 1; h <= MAX_HEIGHT; h++) {
            SHAPES[h] = Block.box(0, 0, 0, 16, h, 16);
        }
    }

    public LayeredBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HEIGHT, MAX_HEIGHT));
    }

    /** Height an item stack places: its height component, or a full block. */
    public static int itemHeight(ItemStack stack) {
        return stack.getOrDefault(ModRegistry.HEIGHT.get(), MAX_HEIGHT);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HEIGHT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(HEIGHT)];
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    /** A full block beside one of 15 pixels is a step of one pixel, not a wall: without this it would cast a dark corner shadow on it. */
    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        ItemStack stack = context.getItemInHand();
        if (!stack.is(asItem()) || state.getValue(HEIGHT) + itemHeight(stack) > MAX_HEIGHT) {
            return false;
        }
        return !context.replacingClickedOnBlock() || context.getClickedFace() == Direction.UP;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        int add = itemHeight(context.getItemInHand());
        BlockState existing = context.getLevel().getBlockState(context.getClickedPos());
        // Merging keeps the existing state (e.g. a painted marking survives stacking).
        return existing.is(this)
                ? existing.setValue(HEIGHT, existing.getValue(HEIGHT) + add)
                : defaultBlockState().setValue(HEIGHT, add);
    }
}
