// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.marking;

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
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Holds the marking of a painted surface. Exists only while the block state has {@code marked=true},
 * so unpainted roads carry no block entity at all.
 */
public class MarkingBlockEntity extends BlockEntity {
    public static final ModelProperty<Marking> MARKING = new ModelProperty<>();

    private @Nullable Marking marking;

    public MarkingBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.MARKING_BE.get(), pos, state);
    }

    public @Nullable Marking getMarking() {
        return marking;
    }

    public void setMarking(Marking marking) {
        this.marking = marking;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag output) {
        super.saveAdditional(output);
        if (marking != null) {
            Nbt.store(output, "marking", Marking.CODEC, marking);
        }
    }

    @Override
    public void load(CompoundTag input) {
        super.load(input);
        marking = Nbt.read(input, "marking", Marking.CODEC).orElse(null);
        if (level != null && level.isClientSide()) {
            requestModelDataUpdate();
            // Re-mesh just this section so the new marking shows up.
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public ModelData getModelData() {
        return marking == null ? ModelData.EMPTY : ModelData.builder().with(MARKING, marking).build();
    }
}
