// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.registry;

import java.util.function.Supplier;
import net.minecraft.resources.Identifier;

/** Something that is registered later; {@link #get} works from then on. */
public class DeferredHolder<R, T extends R> implements Supplier<T> {
    private final Identifier id;
    private T value;

    DeferredHolder(Identifier id) {
        this.id = id;
    }

    void bind(T value) {
        this.value = value;
    }

    public Identifier getId() {
        return id;
    }

    @Override
    public T get() {
        if (value == null) {
            throw new IllegalStateException(id + " is not registered yet");
        }
        return value;
    }
}
