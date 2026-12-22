// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import io.github.avoracore.avoraroads.AvoraRoads;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Loads the sign textures with sharpened mipmaps, so signs stay readable from far away. */
public record SignSprites() implements SpriteSource {
    public static final MapCodec<SignSprites> MAP_CODEC = MapCodec.unit(new SignSprites());
    private static final FileToIdConverter FILES = new FileToIdConverter("textures/block", ".png");

    @Override
    public void run(ResourceManager resources, Output output) {
        FILES.listMatchingResources(resources).forEach((file, resource) -> {
            Identifier id = FILES.fileToId(file).withPrefix("block/");
            if (id.getNamespace().equals(AvoraRoads.MODID) && (id.getPath().startsWith("block/sign/") || id.getPath().startsWith("block/sign_"))) {
                output.add(id, loader -> loader.loadSprite(id, resource, Contents::new));
            }
        });
    }

    @Override
    public MapCodec<SignSprites> codec() {
        return MAP_CODEC;
    }

    private static class Contents extends SpriteContents {
        /** How much of the difference to the neighbours is added on top. */
        private static final float SHARPEN = 0.9F;

        Contents(Identifier id, FrameSize size, NativeImage image, Optional<AnimationMetadataSection> animation,
                List<MetadataSectionType.WithValue<?>> additional, Optional<TextureMetadataSection> texture) {
            super(id, size, image, animation, additional, texture);
        }

        @Override
        public void increaseMipLevel(int mipLevel) {
            super.increaseMipLevel(mipLevel); // keeps the alpha of the vanilla mipmaps
            float[][] rgb = null;
            for (int level = 0; level <= mipLevel; level++) {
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
                int argb = image.getPixel(i % image.getWidth(), i / image.getWidth());
                rgb[0][i] = ARGB.red(argb);
                rgb[1][i] = ARGB.green(argb);
                rgb[2][i] = ARGB.blue(argb);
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
                image.setPixel(x, y, ARGB.color(ARGB.alpha(image.getPixel(x, y)), out[0], out[1], out[2]));
            }
        }
    }
}
