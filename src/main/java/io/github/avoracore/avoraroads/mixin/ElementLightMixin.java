// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.mixin;

import io.github.avoracore.avoraroads.client.ElementLight;
import net.minecraft.client.renderer.block.model.BlockElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockElement.class)
abstract class ElementLightMixin implements ElementLight {
    @Unique
    private int avoraroads$light;

    @Override
    public int avoraroads$light() {
        return avoraroads$light;
    }

    @Override
    public void avoraroads$setLight(int light) {
        avoraroads$light = light;
    }
}
