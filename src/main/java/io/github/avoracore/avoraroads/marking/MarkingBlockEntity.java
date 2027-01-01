// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.marking;

import io.github.avoracore.avoraroads.ModRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import org.jspecify.annotations.Nullable;

/**
 * Holds the marking of a painted surface. Exists only while the block state has {@code marked=true},
 * so unpainted roads carry no block entity at all.
 */
public class MarkingBlockEntity extends BlockEntity {
    public static final ModelProperty<Marking> MARKING = new ModelProperty<>();

    public static final ModelProperty<List<Patch>> PATCHES = new ModelProperty<>();

    public static final ModelProperty<List<Cover>> COVERS = new ModelProperty<>();

    private @Nullable Marking marking;
    /** Lines of a planned road; painting by hand replaces them. */
    private List<Patch> patches = List.of();
    /** Look of the top where the edge of a road runs through the block. */
    private List<Cover> covers = List.of();
    /** What was here before the road; a new plan over this one needs it again. */
    private @Nullable BlockState ground;

    public MarkingBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.MARKING_BE.get(), pos, state);
    }

    public @Nullable Marking getMarking() {
        return marking;
    }

    public List<Patch> getPatches() {
        return patches;
    }

    public void setMarking(Marking marking) {
        set(marking, List.of());
    }

    public List<Cover> getCovers() {
        return covers;
    }

    public @Nullable BlockState getGround() {
        return ground;
    }

    /** Removes lines and markings. @return false if nothing else is left to keep */
    public boolean clearMarking() {
        set(null, List.of());
        return !covers.isEmpty();
    }

    public void setRoad(List<Patch> patches, List<Cover> covers, @Nullable BlockState ground) {
        this.covers = List.copyOf(covers);
        this.ground = ground;
        set(null, List.copyOf(patches));
    }

    private void set(@Nullable Marking marking, List<Patch> patches) {
        this.marking = marking;
        this.patches = patches;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (marking != null) {
            output.store("marking", Marking.CODEC, marking);
        }
        if (!patches.isEmpty()) {
            output.store("patches", Patch.CODEC.listOf(), patches);
        }
        if (!covers.isEmpty()) {
            output.store("covers", Cover.CODEC.listOf(), covers);
        }
        if (ground != null) {
            output.store("ground", BlockState.CODEC, ground);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        marking = input.read("marking", Marking.CODEC).orElse(null);
        patches = input.read("patches", Patch.CODEC.listOf()).orElse(List.of());
        covers = input.read("covers", Cover.CODEC.listOf()).orElse(List.of());
        ground = input.read("ground", BlockState.CODEC).orElse(null);
        if (level != null && level.isClientSide()) {
            requestModelDataUpdate();
            // Re-mesh just this section so the new marking shows up.
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public ModelData getModelData() {
        return modelData(marking, patches, covers);
    }

    /** Empty parts stay out, as if they had never been there. */
    public static ModelData modelData(@Nullable Marking marking, List<Patch> patches, List<Cover> covers) {
        ModelData.Builder data = ModelData.builder();
        if (marking != null) {
            data.with(MARKING, marking);
        }
        if (!patches.isEmpty()) {
            data.with(PATCHES, patches);
        }
        if (!covers.isEmpty()) {
            data.with(COVERS, covers);
        }
        return data.build();
    }
}
