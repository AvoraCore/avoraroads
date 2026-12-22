// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.mixin;

import io.github.avoracore.avoraroads.client.ElementLight;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Writes the light of a glowing element into its quads, where the Fabric renderers look for it. */
@Mixin(BlockModel.class)
abstract class BlockModelMixin {
    @Inject(method = "bakeFace", at = @At("RETURN"))
    private static void avoraroads$glow(BlockElement element, BlockElementFace face, TextureAtlasSprite sprite, Direction side, ModelState rotation, ResourceLocation model, CallbackInfoReturnable<BakedQuad> result) {
        int light = ((ElementLight) element).avoraroads$light();
        if (light > 0) {
            int[] data = result.getReturnValue().getVertices();
            for (int v = 0; v < 4; v++) {
                data[v * 8 + 6] = LightTexture.pack(light, light);
            }
        }
    }
}
