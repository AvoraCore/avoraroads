// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.Surface;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.color.block.BlockTintSources;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;

public class AvoraRoadsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLoadingPlugin.register(context -> context.modifyBlockModelAfterBake().register((model, c) -> BlockModels.wrap(c.state(), model,
                id -> c.baker().materials().get(new Material(id), () -> "avoraroads " + id).sprite())));
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> Tooltips.append(stack, lines));
        ModRegistry.MENUS.values().forEach(m -> MenuScreens.register(m.get(), MachineScreen::new));
        MenuScreens.register(ModRegistry.SIGNAL_CONTROLLER_MENU.get(), SignalControllerScreen::new);
        MenuScreens.register(ModRegistry.PAINT_ROLLER_MENU.get(), PaintRollerScreen::new);
        MenuScreens.register(ModRegistry.ROAD_SIGN_MENU.get(), RoadSignScreen::new);
        FluidRenderingRegistry.register(ModRegistry.TAR.get(), ModRegistry.FLOWING_TAR.get(),
                new FluidModel.Unbaked(new Material(id("block/tar_still")), new Material(id("block/tar_flowing")), null, null));
        BlockEntityRendererRegistry.register(ModRegistry.POLE_SIGN_BE.get(), PoleSignRenderer::new);
        BlockColorRegistry.register(List.of(BlockTintSources.grassBlock()), ModRegistry.SURFACES.get(Surface.GRASS).get());
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(AvoraRoads.MODID, path);
    }
}
