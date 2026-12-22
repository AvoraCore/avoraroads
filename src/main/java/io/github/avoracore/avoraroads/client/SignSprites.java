// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/** Sharpens the mipmaps of the sign textures, so signs stay readable from far away. */
public final class SignSprites {
    /** How much of the difference to the neighbours is added on top. */
    private static final float SHARPEN = 0.9F;

    private SignSprites() {}

    /** Rewrites every level but the first; the alpha of the vanilla mipmaps stays. */
    public static void sharpen(NativeImage[] byMipLevel) {
        float[][] rgb = null;
        for (int level = 0; level < byMipLevel.length; level++) {
            NativeImage image = byMipLevel[level];
            rgb = level == 0 ? read(image) : halve(rgb, image.getWidth(), image.getHeight());
            if (level > 0) {
                writeSharpened(image, rgb);
            }
        }
    }

    private static float[][] read(NativeImage image) {
        float[][] rgb = new float[3][image.getWidth() * image.getHeight()];
        for (int i = 0; i < rgb[0].length; i++) {
            int argb = image.getPixelRGBA(i % image.getWidth(), i / image.getWidth());
            rgb[0][i] = FastColor.ABGR32.red(argb);
            rgb[1][i] = FastColor.ABGR32.green(argb);
            rgb[2][i] = FastColor.ABGR32.blue(argb);
        }
        return rgb;
    }

    /** Plain mean of the stored values: the linear-light mean of vanilla lets dark symbols fade on white. */
    private static float[][] halve(float[][] from, int w, int h) {
        float[][] to = new float[3][w * h];
        for (int c = 0; c < 3; c++) {
            for (int i = 0; i < w * h; i++) {
                int j = i / w * 2 * (w * 2) + i % w * 2;
                to[c][i] = (from[c][j] + from[c][j + 1] + from[c][j + w * 2] + from[c][j + w * 2 + 1]) / 4;
            }
        }
        return to;
    }

    private static void writeSharpened(NativeImage image, float[][] rgb) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] out = new int[3];
        for (int i = 0; i < w * h; i++) {
            int x = i % w;
            int y = i / w;
            for (int c = 0; c < 3; c++) {
                float[] p = rgb[c];
                float around = (p[y * w + Math.max(x - 1, 0)] + p[y * w + Math.min(x + 1, w - 1)]
                        + p[Math.max(y - 1, 0) * w + x] + p[Math.min(y + 1, h - 1) * w + x]) / 4;
                out[c] = Mth.clamp(Math.round(p[i] + SHARPEN * (p[i] - around)), 0, 255);
            }
            image.setPixelRGBA(x, y, FastColor.ABGR32.color(FastColor.ABGR32.alpha(image.getPixelRGBA(x, y)), out[2], out[1], out[0]));
        }
    }
}
