// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.block;

import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Top of a tall street lamp; the arm reaches one block towards {@code facing} (the double one also backwards).
 * It lights the ground below the arm with an invisible {@link Pool} block, because block light alone fades on the way down.
 */
public class MastLampBlock extends DecoBlock.Directional {
    /** Blocks between lamp and ground that still get a pool of light. */
    public static final int REACH = 12;
    private final boolean twoArms;

    public MastLampBlock(Properties properties, boolean twoArms) {
        super(properties, Block.box(6.5, 0, 6.5, 9.5, 16, 9.5));
        this.twoArms = twoArms;
    }

    private boolean reaches(BlockState state, Direction dir) {
        Direction facing = state.getValue(FACING);
        return dir == facing || twoArms && dir == facing.getOpposite();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (level instanceof ServerLevel server) {
            light(state, server, pos, true);
        }
    }

    /** The ground may have changed since. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        light(state, level, pos, true);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (level instanceof ServerLevel server && !state.is(newState.getBlock())) {
            light(state, server, pos, false);
        }
    }

    private void light(BlockState state, ServerLevel level, BlockPos pos, boolean on) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (reaches(state, dir) && level.isLoaded(pos.relative(dir))) {
                light(level, pos.relative(dir), on);
            }
        }
    }

    private static void light(ServerLevel level, BlockPos top, boolean on) {
        BlockPos ground = null;
        BlockPos last = null;
        for (int i = 0; i <= REACH; i++) {
            BlockPos p = top.below(i);
            BlockState s = level.getBlockState(p);
            if (!free(s)) {
                ground = last;
                break;
            }
            last = p;
        }
        for (int i = 0; i <= REACH; i++) {
            BlockPos p = top.below(i);
            BlockState s = level.getBlockState(p);
            if (!free(s)) {
                break;
            }
            boolean pool = !s.isAir();
            boolean wanted = on && p.equals(ground);
            if (pool != wanted) {
                level.setBlockAndUpdate(p, wanted ? ModRegistry.LIGHT_POOL.get().defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static boolean free(BlockState state) {
        return state.isAir() || state.getBlock() instanceof Pool;
    }

    /** Invisible light on the ground. Goes away by itself when no lamp shines on it any more. */
    public static class Pool extends Block {
        public Pool(Properties properties) {
            super(properties);
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            for (int i = 0; i <= REACH && free(level.getBlockState(pos.above(i))); i++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    BlockState lamp = level.getBlockState(pos.above(i).relative(dir.getOpposite()));
                    if (lamp.getBlock() instanceof MastLampBlock b && b.reaches(lamp, dir)) {
                        return;
                    }
                }
            }
            level.removeBlock(pos, false);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Shapes.empty();
        }

        @Override
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.INVISIBLE;
        }

        @Override
        protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
            return true;
        }

        @Override
        protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
            return 1.0F;
        }
    }
}
