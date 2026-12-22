// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.datagen;

import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.LayeredBlock;
import io.github.avoracore.avoraroads.block.RoadSurfaceBlock;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.advancements.predicates.StatePropertiesPredicate;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.SetComponentsFunction;
import net.minecraft.world.level.storage.loot.predicates.MatchBlock;
import io.github.avoracore.avoraroads.traffic.RoadSignBlock;
import net.minecraft.world.level.storage.loot.functions.CopyBlockState;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

public class ModBlockLoot extends BlockLootSubProvider {
    public ModBlockLoot(LootTableSubProvider.Context context) {
        super(Set.of(), FeatureFlags.DEFAULT_FLAGS, context);
    }

    @Override
    protected void generate() {
        ModRegistry.SURFACES.values().forEach(b -> add(b.get(), this::surfaceDrop));
        ModRegistry.SIDEWALKS.values().forEach(b -> add(b.get(), this::surfaceDrop));
        ModRegistry.CURBS.values().forEach(b -> dropSelf(b.get()));
        dropSelf(ModRegistry.DIAGONAL_ROAD.get());
        ModRegistry.DECO.forEach(b -> dropSelf(b.get()));
        ModRegistry.MACHINES.values().forEach(b -> dropSelf(b.get()));
        ModRegistry.TRAFFIC.forEach(b -> dropSelf(b.get()));
        add(ModRegistry.ROAD_SIGN.get(), b -> LootTable.lootTable().withPool(applyExplosionCondition(b, LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(b).apply(CopyBlockState.copyState(b).copy(RoadSignBlock.SIGN))))));
    }

    /** Drops the surface with its height; a full block (16) drops a plain item. */
    private LootTable.Builder surfaceDrop(Block block) {
        return LootTable.lootTable().withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add((LootPoolEntryContainer.Builder<?>) applyExplosionDecay(block, LootItem.lootTableItem(block)
                        .apply(IntStream.range(1, LayeredBlock.MAX_HEIGHT).boxed().toList(), h -> SetComponentsFunction
                                .setComponent(ModRegistry.HEIGHT.get(), h)
                                .when(MatchBlock.blockMatches(blocks, block,
                                        StatePropertiesPredicate.Builder.properties().hasProperty(LayeredBlock.HEIGHT, h)))))));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModRegistry.BLOCKS.getEntries().stream().map(h -> (Block) h.value()).toList();
    }
}
