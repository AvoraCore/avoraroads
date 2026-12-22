// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.RoadPart;
import io.github.avoracore.avoraroads.block.Surface;
import io.github.avoracore.avoraroads.traffic.RoadSignBlock;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.SimpleFluidRenderHandler;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class AvoraRoadsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLoadingPlugin.register(context -> {
            Map<ModelResourceLocation, BlockState> states = states();
            context.modifyModelAfterBake().register((model, c) -> model != null && c.topLevelId() != null && states.containsKey(c.topLevelId())
                    ? BlockModels.wrap(states.get(c.topLevelId()), model, id -> c.textureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, id))) : model);
        });
        // Which model a stack shows: the item models list one per height and per sign.
        ModRegistry.SURFACE_ITEMS.values().forEach(i -> ItemProperties.register(i.get(), id("height"), (stack, level, holder, seed) -> stack.getOrDefault(ModRegistry.HEIGHT.get(), 16) / 16F));
        ItemProperties.register(ModRegistry.ROAD_SIGN.get().asItem(), id("sign"), (stack, level, holder, seed) -> RoadSignBlock.selected(stack).ordinal() / 1024F);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> Tooltips.append(stack, lines));
        ModRegistry.MENUS.values().forEach(m -> MenuScreens.register(m.get(), MachineScreen::new));
        MenuScreens.register(ModRegistry.SIGNAL_CONTROLLER_MENU.get(), SignalControllerScreen::new);
        MenuScreens.register(ModRegistry.PAINT_ROLLER_MENU.get(), PaintRollerScreen::new);
        MenuScreens.register(ModRegistry.ROAD_SIGN_MENU.get(), RoadSignScreen::new);
        FluidRenderHandlerRegistry.INSTANCE.register(ModRegistry.TAR.get(), ModRegistry.FLOWING_TAR.get(),
                new SimpleFluidRenderHandler(id("block/tar_still"), id("block/tar_flowing")));
        BlockEntityRenderers.register(ModRegistry.POLE_SIGN_BE.get(), PoleSignRenderer::new);
        ColorProviderRegistry.BLOCK.register((state, level, pos, index) -> level != null && pos != null ? BiomeColors.getAverageGrassColor(level, pos)
                : GrassColor.getDefaultColor(), ModRegistry.SURFACES.get(Surface.GRASS).get());
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), ModRegistry.ROAD_FENCE.get(), ModRegistry.ROAD_SIGN.get(),
                ModRegistry.PARTS.get(RoadPart.ISLAND_BEACON).get(), ModRegistry.PARTS.get(RoadPart.WALKWAY_GRATING).get());
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), ModRegistry.POLE_SIGNS.values().stream().map(b -> b.get()).toArray(Block[]::new));
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.translucent(), ModRegistry.PARTS.get(RoadPart.GLASS_NOISE_BARRIER).get());
    }

    private static Map<ModelResourceLocation, BlockState> states() {
        Map<ModelResourceLocation, BlockState> states = new HashMap<>();
        ModRegistry.BLOCKS.getEntries().forEach(b -> b.get().getStateDefinition().getPossibleStates().forEach(s -> states.put(BlockModelShaper.stateToModelLocation(s), s)));
        return states;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, path);
    }
}
