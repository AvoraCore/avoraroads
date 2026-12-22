// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/** Draws single quads. */
final class Quads {
    private static final RenderMaterial CUTOUT = RendererAccess.INSTANCE.getRenderer().materialFinder().blendMode(BlendMode.CUTOUT).find();

    private Quads() {}

    /** The colour is baked in, nothing tints the quad later. Texture coordinates run from 0 to 1 over the sprite. */
    static void emit(QuadEmitter out, BlockFace face, Direction side, @Nullable Direction cull, float[][] corners, float[][] uv) {
        for (int v = 0; v < 4; v++) {
            out.pos(v, corners[v][0], corners[v][1], corners[v][2]);
            out.uv(v, face.sprite().getU(uv[v][0] * 16), face.sprite().getV(uv[v][1] * 16));
            out.color(v, face.tint());
        }
        out.nominalFace(side);
        out.cullFace(cull);
        out.material(CUTOUT);
        out.emit();
    }
}
