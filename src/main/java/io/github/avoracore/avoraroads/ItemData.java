// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads;

import com.mojang.serialization.Codec;
import io.github.avoracore.avoraroads.block.Nbt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** A value an item stack carries in its tag. */
public record ItemData<T>(String key, Codec<T> codec) {
    public @Nullable T get(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? null : Nbt.read(tag, key, codec).orElse(null);
    }

    public T getOrDefault(ItemStack stack, T fallback) {
        T value = get(stack);
        return value == null ? fallback : value;
    }

    public void set(ItemStack stack, T value) {
        Nbt.store(stack.getOrCreateTag(), key, codec, value);
    }
}
