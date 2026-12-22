// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.mojang.serialization.MapCodec;
import io.github.avoracore.avoraroads.ModRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Lets item models choose by the height a surface stack places. */
public record HeightProperty() implements RangeSelectItemModelProperty {
    public static final MapCodec<HeightProperty> MAP_CODEC = MapCodec.unit(new HeightProperty());

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
        return stack.getOrDefault(ModRegistry.HEIGHT.get(), 16);
    }

    @Override
    public MapCodec<HeightProperty> type() {
        return MAP_CODEC;
    }
}
