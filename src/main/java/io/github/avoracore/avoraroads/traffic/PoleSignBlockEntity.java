// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import io.github.avoracore.avoraroads.block.Nbt;
import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The number shown on a speed limit or route sign. */
public class PoleSignBlockEntity extends BlockEntity {
    private int value;

    public PoleSignBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.POLE_SIGN_BE.get(), pos, state);
        this.value = ((PoleSignBlock) state.getBlock()).kind.defaultValue;
    }

    public int value() {
        return value;
    }

    public void setValue(int value) {
        this.value = value;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag output) {
        super.saveAdditional(output);
        output.putInt("value", value);
    }

    @Override
    public void load(CompoundTag input) {
        super.load(input);
        value = Nbt.getIntOr(input, "value", value);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
