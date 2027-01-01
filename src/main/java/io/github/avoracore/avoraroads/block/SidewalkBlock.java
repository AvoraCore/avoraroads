// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.block;

import io.github.avoracore.avoraroads.ModRegistry;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jspecify.annotations.Nullable;

/**
 * Sidewalk in any height. A side connected to another sidewalk or a curb shows plain paving;
 * an open side shows a curb-stone rim.
 */
public class SidewalkBlock extends LayeredBlock {
    public static final Map<Direction, BooleanProperty> SIDES = Map.of(
            Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST, BlockStateProperties.EAST,
            Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST);

    public enum Type {
        CONCRETE("concrete_sidewalk", "Concrete Sidewalk", "Gehwegplatten", "avoraroads:block/sidewalk_slabs"),
        PAVED("paved_sidewalk", "Paved Sidewalk", "Gehwegpflaster", "avoraroads:block/sidewalk_paving");

        public final String id;
        public final String nameEn;
        public final String nameDe;
        public final String texture;

        Type(String id, String nameEn, String nameDe, String texture) {
            this.id = id;
            this.nameEn = nameEn;
            this.nameDe = nameDe;
            this.texture = texture;
        }
    }

    /** Texture of the rim on open sides. */
    public static final String RIM_TEXTURE = "avoraroads:block/curb_stone";

    public SidewalkBlock(Properties properties) {
        super(properties);
        BlockState state = defaultBlockState();
        for (BooleanProperty p : SIDES.values()) {
            state = state.setValue(p, false);
        }
        registerDefaultState(state);
    }

    public static boolean connectsTo(BlockState neighbour) {
        return neighbour.getBlock() instanceof SidewalkBlock || neighbour.getBlock() instanceof CurbBlock
                || neighbour.is(ModRegistry.SURFACES.get(Surface.CURB_STONE).get()) || neighbour.is(ModRegistry.SURFACES.get(Surface.GRANITE).get());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        SIDES.values().forEach(builder::add);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : withConnections(state, context.getLevel(), context.getClickedPos());
    }

    public static BlockState withConnections(BlockState state, BlockGetter level, BlockPos pos) {
        for (Map.Entry<Direction, BooleanProperty> side : SIDES.entrySet()) {
            state = state.setValue(side.getValue(), connectsTo(level.getBlockState(pos.relative(side.getKey()))));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        BooleanProperty side = SIDES.get(direction);
        return side == null ? state : state.setValue(side, connectsTo(neighbourState));
    }
}
