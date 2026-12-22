// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.client.SignSprites;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives the sign textures sharper mipmaps. */
@Mixin(SpriteContents.class)
abstract class SpriteContentsMixin {
    @Shadow
    private NativeImage[] byMipLevel;

    @Shadow
    @Final
    private ResourceLocation name;

    @Inject(method = "increaseMipLevel", at = @At("TAIL"))
    private void avoraroads$sharpenSigns(int mipLevel, CallbackInfo info) {
        if (name.getNamespace().equals(AvoraRoads.MODID) && (name.getPath().startsWith("block/sign/") || name.getPath().startsWith("block/sign_"))) {
            SignSprites.sharpen(byMipLevel);
        }
    }
}
