// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.Surface;
import io.github.avoracore.avoraroads.datagen.ModBlockLoot;
import io.github.avoracore.avoraroads.datagen.ModBlockTags;
import io.github.avoracore.avoraroads.datagen.ModLang;
import io.github.avoracore.avoraroads.datagen.ModModels;
import io.github.avoracore.avoraroads.datagen.ModRecipes;
import java.util.List;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent;

@Mod(value = AvoraRoads.MODID, dist = Dist.CLIENT)
public class AvoraRoadsClient {
    public AvoraRoadsClient(IEventBus bus) {
        bus.addListener(AvoraRoadsClient::tints);
        bus.addListener((RegisterBlockStateModels e) -> {
            e.registerModel(Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "marked_surface"), MarkedSurfaceModel.Unbaked.MAP_CODEC);
            e.registerModel(Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "diagonal_road"), DiagonalRoadModel.Unbaked.MAP_CODEC);
            e.registerModel(Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "grounded"), GroundedModel.Unbaked.MAP_CODEC);
        });
        bus.addListener((RegisterSpriteSourcesEvent e) -> e.register(Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "sharp_signs"), SignSprites.MAP_CODEC));
        bus.addListener((RegisterMenuScreensEvent e) -> {
            ModRegistry.MENUS.values().forEach(m -> e.register(m.get(), MachineScreen::new));
            e.register(ModRegistry.SIGNAL_CONTROLLER_MENU.get(), SignalControllerScreen::new);
            e.register(ModRegistry.PAINT_ROLLER_MENU.get(), PaintRollerScreen::new);
            e.register(ModRegistry.ROAD_SIGN_MENU.get(), RoadSignScreen::new);
        });
        bus.addListener((RegisterFluidModelsEvent e) -> e.register(new FluidModel.Unbaked(
                new Material(Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "block/tar_still")),
                new Material(Identifier.fromNamespaceAndPath(AvoraRoads.MODID, "block/tar_flowing")),
                null, (FluidTintSource) null), ModRegistry.TAR, ModRegistry.FLOWING_TAR));
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(ModRegistry.POLE_SIGN_BE.get(), PoleSignRenderer::new));
        NeoForge.EVENT_BUS.addListener(RoadPlannerClient::click);
        NeoForge.EVENT_BUS.addListener(RoadPlannerClient::tick);
        NeoForge.EVENT_BUS.addListener(RoadPreview::render);
        NeoForge.EVENT_BUS.addListener(RoadPlannerScreen::hideHud);
        bus.addListener(AvoraRoadsClient::gatherData);
        bus.addListener(AvoraRoadsClient::gatherRegistryEntries);
    }

    private static void tints(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(BlockTintSources.grassBlock()), ModRegistry.SURFACES.get(Surface.GRASS).get());
    }

    // Client and server data run in one clientData pass, like NeoForge itself does.
    private static void gatherData(GatherDataEvent.Client event) {
        event.createProvider(ModModels::new);
        event.createProvider(ModBlockTags::new);
        event.createProvider(ModLang::english);
        event.createProvider(ModLang::german);
    }

    private static void gatherRegistryEntries(GatherDataRegistryEntriesEvent event) {
        event.lootTable(new LootTableProvider.SubProviderEntry(ModBlockLoot::new, LootContextParamSets.BLOCK))
                .recipe(ModRecipes::new);
    }
}
