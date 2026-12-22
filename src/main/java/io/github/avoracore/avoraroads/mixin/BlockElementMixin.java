// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.mixin;

import com.google.gson.JsonObject;
import net.minecraft.util.GsonHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** This version refuses steep model rotations although it can draw them; newer versions allow every angle. */
@Mixin(targets = "net.minecraft.client.renderer.block.model.BlockElement$Deserializer")
abstract class BlockElementMixin {
    @Inject(method = "getAngle", at = @At("HEAD"), cancellable = true)
    private void avoraroads$anyAngle(JsonObject json, CallbackInfoReturnable<Float> result) {
        result.setReturnValue(GsonHelper.getAsFloat(json, "angle"));
    }
}
