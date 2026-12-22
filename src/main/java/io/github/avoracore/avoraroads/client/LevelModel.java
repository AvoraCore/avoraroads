// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A block model that changes with its surroundings. Everything it draws ends up in the chunk mesh. */
abstract class LevelModel implements BlockStateModel {
    /** Draws the plain model below. */
    interface Base {
        void emit(Predicate<@Nullable Direction> cull);

        /** All quads, changed one by one. */
        void changed(Consumer<MutableQuadView> change);
    }

    protected final BlockStateModel base;

    LevelModel(BlockStateModel base) {
        this.base = base;
    }

    /** Everything the drawn geometry depends on. */
    protected abstract Object look(BlockAndTintGetter level, BlockPos pos, BlockState state);

    protected abstract void emit(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, Base base, Predicate<@Nullable Direction> cull);

    private record GeometryKey(LevelModel model, Object base, Object look) {}

    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        Object key = base.createGeometryKey(level, pos, state, random);
        return key == null ? null : new GeometryKey(this, key, look(level, pos, state));
    }

    @Override
    public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cull) {
        emit(out, level, pos, state, new Base() {
            @Override
            public void emit(Predicate<@Nullable Direction> c) {
                base.emitQuads(out, level, pos, state, random, c);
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

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
        base.collectParts(random, parts);
    }

    @Override
    public Material.Baked particleMaterial() {
        return base.particleMaterial();
    }

    @Override
    public int materialFlags() {
        return base.materialFlags();
    }
}
