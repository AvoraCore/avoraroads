// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** Builds quads in the packed vertex format: x, y, z, colour (ABGR), u, v, light, normal per corner. */
final class Quads {
    static final int STRIDE = 8;
    static final int COLOR = 3;
    static final int U = 4;

    private Quads() {}

    /** Untinted quad; the colour is baked in. Texture coordinates run from 0 to 1 over the sprite. */
    static BakedQuad of(TextureAtlasSprite sprite, int argb, Direction side, float[][] corners, float[][] uv) {
        int[] data = new int[4 * STRIDE];
        for (int v = 0; v < 4; v++) {
            for (int axis = 0; axis < 3; axis++) {
                data[v * STRIDE + axis] = Float.floatToRawIntBits(corners[v][axis]);
            }
            data[v * STRIDE + COLOR] = abgr(argb);
            data[v * STRIDE + U] = Float.floatToRawIntBits(sprite.getU(uv[v][0] * 16));
            data[v * STRIDE + U + 1] = Float.floatToRawIntBits(sprite.getV(uv[v][1] * 16));
        }
        return new BakedQuad(data, -1, side, sprite, true);
    }

    static int abgr(int argb) {
        return argb & 0xFF00FF00 | (argb & 0xFF) << 16 | argb >> 16 & 0xFF;
    }
}
