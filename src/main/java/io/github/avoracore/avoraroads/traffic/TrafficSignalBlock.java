// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.traffic;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Traffic or pedestrian signal. Shows {@link Light#UNLINKED} until a signal controller drives it. */
public class TrafficSignalBlock extends PoleMountedBlock {
    public enum Light implements StringRepresentable {
        UNLINKED, GO, CAUTION, STOP;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Light> LIGHT = EnumProperty.create("light", Light.class);
    public final boolean pedestrian;

    public TrafficSignalBlock(Properties properties, boolean pedestrian) {
        super(properties, pedestrian ? 4 : 6, pedestrian ? 4 : 0, pedestrian ? 12 : 16, pedestrian ? 3 : 6);
        this.pedestrian = pedestrian;
        registerDefaultState(defaultBlockState().setValue(LIGHT, Light.UNLINKED));
    }

    /** A lit signal glows a little; unlinked ones are dark. */
    public static int lightLevel(BlockState state) {
        return state.getValue(LIGHT) == Light.UNLINKED ? 0 : 6;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIGHT);
    }
}
