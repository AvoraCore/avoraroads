// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.datagen;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.RoadPart;
import io.github.avoracore.avoraroads.block.Surface;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.data.BlockTagsProvider;

public class ModBlockTags extends BlockTagsProvider {
    public static final TagKey<Block> ROAD_SURFACES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "road_surfaces"));

    public ModBlockTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup, AvoraRoads.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        ModRegistry.SURFACES.forEach((s, block) -> {
            tag(s.hard ? BlockTags.MINEABLE_WITH_PICKAXE : BlockTags.MINEABLE_WITH_SHOVEL).add(ResourceKey.create(Registries.BLOCK, block.getId()));
            tag(ROAD_SURFACES).add(ResourceKey.create(Registries.BLOCK, block.getId()));
        });
        ModRegistry.SIDEWALKS.values().forEach(b -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ResourceKey.create(Registries.BLOCK, b.getId())));
        ModRegistry.CURBS.values().forEach(b -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ResourceKey.create(Registries.BLOCK, b.getId())));
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ResourceKey.create(Registries.BLOCK, ModRegistry.DIAGONAL_ROAD.getId()));
        ModRegistry.DECO.forEach(b -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ResourceKey.create(Registries.BLOCK, b.getId())));
        ModRegistry.MACHINES.values().forEach(b -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ResourceKey.create(Registries.BLOCK, b.getId())));
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ResourceKey.create(Registries.BLOCK, ModRegistry.ROAD_SIGN.getId()));
        ModRegistry.TRAFFIC.forEach(b -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ResourceKey.create(Registries.BLOCK, b.getId())));
        ModRegistry.PARTS.forEach((p, b) -> {
            if (p.kind == RoadPart.Kind.FENCE) {
                tag(BlockTags.FENCES).add(ResourceKey.create(Registries.BLOCK, b.getId()));
            }
        });
        // Rails and fences join vanilla fences (FenceBlock connects by this tag).
        tag(BlockTags.FENCES).add(ResourceKey.create(Registries.BLOCK, ModRegistry.GUARD_RAIL.getId()), ResourceKey.create(Registries.BLOCK, ModRegistry.ROAD_FENCE.getId()));
    }
}
