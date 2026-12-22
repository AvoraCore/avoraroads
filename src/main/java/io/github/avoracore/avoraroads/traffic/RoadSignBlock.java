// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Any German road sign; the item carries its choice in the vanilla {@code block_state} component. */
public class RoadSignBlock extends PoleMountedBlock {
    public static final EnumProperty<RoadSign> SIGN = EnumProperty.create("sign", RoadSign.class);

    public RoadSignBlock(Properties properties) {
        super(properties, 16, 0, 16, 1.5);
        registerDefaultState(defaultBlockState().setValue(SIGN, RoadSign.Z206));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SIGN);
    }

    public static ItemStack stack(RoadSign sign) {
        ItemStack stack = new ItemStack(ModRegistry.ROAD_SIGN.get());
        select(stack, sign);
        return stack;
    }

    public static void select(ItemStack stack, RoadSign sign) {
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(SIGN, sign));
    }

    public static RoadSign selected(ItemStack stack) {
        RoadSign sign = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(SIGN);
        return sign == null ? RoadSign.Z206 : sign;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return stack(state.getValue(SIGN));
    }
}
