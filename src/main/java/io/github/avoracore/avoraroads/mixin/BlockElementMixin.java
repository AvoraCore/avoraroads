// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.mixin;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.avoracore.avoraroads.client.ElementLight;
import java.lang.reflect.Type;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.util.GsonHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** This version refuses steep model rotations although it can draw them, and does not know light_emission; newer versions have both. */
@Mixin(targets = "net.minecraft.client.renderer.block.model.BlockElement$Deserializer")
abstract class BlockElementMixin {
    @Inject(method = "getAngle", at = @At("HEAD"), cancellable = true)
    private void avoraroads$anyAngle(JsonObject json, CallbackInfoReturnable<Float> result) {
        result.setReturnValue(GsonHelper.getAsFloat(json, "angle"));
    }

    @Inject(method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;Lcom/google/gson/JsonDeserializationContext;)Lnet/minecraft/client/renderer/block/model/BlockElement;",
            at = @At("RETURN"))
    private void avoraroads$readLight(JsonElement json, Type type, JsonDeserializationContext context, CallbackInfoReturnable<BlockElement> result) {
        ((ElementLight) result.getReturnValue()).avoraroads$setLight(GsonHelper.getAsInt(json.getAsJsonObject(), "light_emission", 0));
    }
}
