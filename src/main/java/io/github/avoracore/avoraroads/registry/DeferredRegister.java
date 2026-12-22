// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.registry;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Collects the entries of one registry in declaration order and registers them when {@link #register()} is called. */
public class DeferredRegister<R> {
    private final Registry<R> registry;
    private final String namespace;
    private final Map<DeferredHolder<R, ? extends R>, Runnable> entries = new LinkedHashMap<>();

    private DeferredRegister(Registry<R> registry, String namespace) {
        this.registry = registry;
        this.namespace = namespace;
    }

    public static <R> DeferredRegister<R> create(Registry<R> registry, String namespace) {
        return new DeferredRegister<>(registry, namespace);
    }

    public static Blocks createBlocks(String namespace) {
        return new Blocks(namespace);
    }

    public static Items createItems(String namespace) {
        return new Items(namespace);
    }

    public <T extends R> DeferredHolder<R, T> register(String name, Supplier<? extends T> factory) {
        return add(new DeferredHolder<>(id(name)), factory);
    }

    protected ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(namespace, name);
    }

    protected <T extends R, H extends DeferredHolder<R, T>> H add(H holder, Supplier<? extends T> factory) {
        entries.put(holder, () -> holder.bind(Registry.register(registry, holder.getId(), factory.get())));
        return holder;
    }

    public Collection<DeferredHolder<R, ? extends R>> getEntries() {
        return entries.keySet();
    }

    public void register() {
        entries.values().forEach(Runnable::run);
    }

    public static class Blocks extends DeferredRegister<Block> {
        private Blocks(String namespace) {
            super(BuiltInRegistries.BLOCK, namespace);
        }

        public <B extends Block> DeferredBlock<B> registerBlock(String name, Function<BlockBehaviour.Properties, ? extends B> factory,
                UnaryOperator<BlockBehaviour.Properties> properties) {
            ResourceLocation id = id(name);
            return add(new DeferredBlock<>(id), () -> factory.apply(properties.apply(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)))));
        }
    }

    public static class Items extends DeferredRegister<Item> {
        private Items(String namespace) {
            super(BuiltInRegistries.ITEM, namespace);
        }

        public <I extends Item> DeferredItem<I> registerItem(String name, Function<Item.Properties, ? extends I> factory, UnaryOperator<Item.Properties> properties) {
            ResourceLocation id = id(name);
            return add(new DeferredItem<>(id), () -> factory.apply(properties.apply(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)))));
        }

        public DeferredItem<Item> registerSimpleItem(String name) {
            return registerItem(name, Item::new, UnaryOperator.identity());
        }

        public DeferredItem<BlockItem> registerSimpleBlockItem(DeferredBlock<?> block) {
            return registerItem(block.getId().getPath(), p -> new BlockItem(block.get(), p), Item.Properties::useBlockDescriptionPrefix);
        }
    }

    public static DataComponents createDataComponents(String namespace) {
        return new DataComponents(namespace);
    }

    public static class DataComponents extends DeferredRegister<DataComponentType<?>> {
        private DataComponents(String namespace) {
            super(BuiltInRegistries.DATA_COMPONENT_TYPE, namespace);
        }

        public <T> DeferredHolder<DataComponentType<?>, DataComponentType<T>> registerComponentType(String name, UnaryOperator<DataComponentType.Builder<T>> builder) {
            return register(name, () -> builder.apply(DataComponentType.builder()).build());
        }
    }
}
