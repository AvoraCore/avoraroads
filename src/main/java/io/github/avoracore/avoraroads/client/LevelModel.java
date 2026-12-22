// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.DelegateBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A block model that changes with its surroundings. Everything it draws ends up in the chunk mesh. */
abstract class LevelModel extends DelegateBakedModel {
    /** Draws the plain model below. */
    interface Base {
        void emit(Predicate<@Nullable Direction> cull);

        /** All quads, changed one by one. */
        void changed(Consumer<MutableQuadView> change);
    }

    LevelModel(BakedModel base) {
        super(base);
    }

    /** Everything the drawn geometry depends on. */
    protected abstract Object look(BlockAndTintGetter level, BlockPos pos, BlockState state);

    protected abstract void emit(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, Base base, Predicate<@Nullable Direction> cull);

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(QuadEmitter out, BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, Predicate<@Nullable Direction> cull) {
        emit(out, level, pos, state, new Base() {
            @Override
            public void emit(Predicate<@Nullable Direction> c) {
                LevelModel.super.emitBlockQuads(out, level, state, pos, random, c);
            }

            @Override
            public void changed(Consumer<MutableQuadView> change) {
                out.pushTransform(q -> {
                    change.accept(q);
                    return true;
                });
                emit(d -> false);
                out.popTransform();
            }
        }, cull);
    }
}
