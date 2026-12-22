// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import net.minecraft.world.level.BlockGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.BlockItem;
import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Any German road sign; the item carries its choice in the vanilla {@code BlockStateTag}. */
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
        stack.getOrCreateTagElement(BlockItem.BLOCK_STATE_TAG).putString("sign", sign.getSerializedName());
    }

    public static RoadSign selected(ItemStack stack) {
        CompoundTag tag = stack.getTagElement(BlockItem.BLOCK_STATE_TAG);
        return tag == null ? RoadSign.Z206 : SIGN.getValue(tag.getString("sign")).orElse(RoadSign.Z206);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return stack(state.getValue(SIGN));
    }
}
