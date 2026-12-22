// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** Look and height of both halves of a {@link DiagonalRoadBlock}. */
public class DiagonalRoadBlockEntity extends BlockEntity {
    public static final ModelProperty<Halves> HALVES = new ModelProperty<>();

    /** The block whose look the half has, and its height in pixels. */
    public record Half(BlockState block, int height) {
        private static final Codec<Integer> HEIGHT = Codec.intRange(1, LayeredBlock.MAX_HEIGHT);
        /** Saved before other blocks than road surfaces were possible. */
        private static final Codec<Half> SURFACE_ONLY = RecordCodecBuilder.create(i -> i.group(
                StringRepresentable.fromValues(Surface::values).fieldOf("surface").forGetter(h -> Surface.ASPHALT),
                HEIGHT.fieldOf("height").forGetter(Half::height)).apply(i, Half::of));
        public static final Codec<Half> CODEC = Codec.withAlternative(RecordCodecBuilder.create(i -> i.group(
                BlockState.CODEC.fieldOf("block").forGetter(Half::block),
                HEIGHT.fieldOf("height").forGetter(Half::height)).apply(i, Half::new)), SURFACE_ONLY);

        public static Half of(Surface surface, int height) {
            return new Half(ModRegistry.SURFACES.get(surface).get().defaultBlockState(), height);
        }

        public static Half asphalt() {
            return of(Surface.ASPHALT, LayeredBlock.MAX_HEIGHT);
        }
    }

    public record Halves(Half left, Half right) {}

    private Half left = Half.asphalt();
    private Half right = Half.asphalt();

    public DiagonalRoadBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.DIAGONAL_BE.get(), pos, state);
    }

    public Half left() {
        return left;
    }

    public Half right() {
        return right;
    }

    public void setHalves(Half left, Half right) {
        this.left = left;
        this.right = right;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
        super.saveAdditional(output, registries);
        Nbt.store(output, "left", Half.CODEC, left);
        Nbt.store(output, "right", Half.CODEC, right);
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        left = Nbt.read(input, "left", Half.CODEC).orElse(Half.asphalt());
        right = Nbt.read(input, "right", Half.CODEC).orElse(Half.asphalt());
        if (level != null && level.isClientSide()) {
            requestModelDataUpdate();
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
        return ModelData.of(HALVES, new Halves(left, right));
    }
}
