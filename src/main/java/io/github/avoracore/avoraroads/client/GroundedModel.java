// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.block.DecoBlock;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;

/**
 * Adapts a road part to the block below: lowers it onto thin surfaces and, with a collar, gives its
 * concrete collar the top texture of that block.
 */
class GroundedModel extends LevelModel {
    private final @Nullable TextureAtlasSprite collar;

    /** {@code collar}: the texture to replace, null when the part has no collar. */
    GroundedModel(BlockStateModel base, @Nullable TextureAtlasSprite collar) {
        super(base);
        this.collar = collar;
    }

    private record Ground(@Nullable BlockFace face, float drop) {}

    @Override
    protected Ground look(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return new Ground(collar == null ? null : BlockFace.top(level, pos.below(), level.getBlockState(pos.below())), DecoBlock.drop(level, pos));
    }

    @Override
    protected void emit(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, Base base, Predicate<@Nullable Direction> cull) {
        Ground ground = look(level, pos, state);
        if (ground.drop() == 0 && ground.face() == null) {
            base.emit(cull);
            return;
        }
        out.pushTransform(q -> {
            adapt(q, ground);
            return true;
        });
        base.emit(d -> false); // lowered faces no longer touch the neighbour, so none is culled
        out.popTransform();
    }

    private void adapt(MutableQuadView q, Ground ground) {
        BlockFace to = ground.face() != null && uses(q, collar) ? ground.face() : null;
        boolean up = q.nominalFace() == Direction.UP;
        for (int v = 0; v < 4; v++) {
            if (to != null) {
                // The top continues the pattern of the ground whichever way the part faces.
                float u = up ? q.x(v) : (q.u(v) - collar.getU0()) / (collar.getU1() - collar.getU0());
                float w = up ? q.z(v) : (q.v(v) - collar.getV0()) / (collar.getV1() - collar.getV0());
                q.uv(v, to.sprite().getU(u), to.sprite().getV(w));
                q.color(v, to.tint());
            }
            q.pos(v, q.x(v), q.y(v) - ground.drop(), q.z(v));
        }
        q.cullFace(null);
    }

    /** Whether the quad shows that sprite: its texture centre lies inside. */
    private static boolean uses(MutableQuadView q, TextureAtlasSprite sprite) {
        float u = (q.u(0) + q.u(1) + q.u(2) + q.u(3)) / 4;
        float v = (q.v(0) + q.v(1) + q.v(2) + q.v(3)) / 4;
        return u > sprite.getU0() && u < sprite.getU1() && v > sprite.getV0() && v < sprite.getV1();
    }
}
