// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.registry;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegisterEvent;

/** Collects the entries of one registry in declaration order and hands them over when Forge asks for them. */
public class DeferredRegister<R> {
    private final ResourceKey<? extends Registry<R>> registry;
    private final String namespace;
    private final Map<DeferredHolder<R, ? extends R>, Supplier<? extends R>> entries = new LinkedHashMap<>();

    private DeferredRegister(ResourceKey<? extends Registry<R>> registry, String namespace) {
        this.registry = registry;
        this.namespace = namespace;
    }

    public static <R> DeferredRegister<R> create(ResourceKey<? extends Registry<R>> registry, String namespace) {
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
        return new ResourceLocation(namespace, name);
    }

    protected <T extends R, H extends DeferredHolder<R, T>> H add(H holder, Supplier<? extends T> factory) {
        entries.put(holder, () -> {
            T value = factory.get();
            holder.bind(value);
            return value;
        });
        return holder;
    }

    public Collection<DeferredHolder<R, ? extends R>> getEntries() {
        return entries.keySet();
    }

    public void register(IEventBus bus) {
        bus.addListener((RegisterEvent event) -> entries.forEach((holder, factory) -> event.register(registry, holder.getId(), factory::get)));
    }

    public static class Blocks extends DeferredRegister<Block> {
        private Blocks(String namespace) {
            super(Registries.BLOCK, namespace);
        }

        public <B extends Block> DeferredBlock<B> registerBlock(String name, Function<BlockBehaviour.Properties, ? extends B> factory,
                UnaryOperator<BlockBehaviour.Properties> properties) {
            ResourceLocation id = id(name);
            return add(new DeferredBlock<>(id), () -> factory.apply(properties.apply(BlockBehaviour.Properties.of())));
        }
    }

    public static class Items extends DeferredRegister<Item> {
        private Items(String namespace) {
            super(Registries.ITEM, namespace);
        }

        public <I extends Item> DeferredItem<I> registerItem(String name, Function<Item.Properties, ? extends I> factory, UnaryOperator<Item.Properties> properties) {
            ResourceLocation id = id(name);
            return add(new DeferredItem<>(id), () -> factory.apply(properties.apply(new Item.Properties())));
        }

        public DeferredItem<Item> registerSimpleItem(String name) {
            return registerItem(name, Item::new, UnaryOperator.identity());
        }

        public DeferredItem<BlockItem> registerSimpleBlockItem(DeferredBlock<?> block) {
            return registerItem(block.getId().getPath(), p -> new BlockItem(block.get(), p), UnaryOperator.identity());
        }
    }
}
