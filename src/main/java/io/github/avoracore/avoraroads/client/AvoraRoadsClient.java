// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import net.minecraftforge.client.event.EntityRenderersEvent;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.Surface;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.GrassColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import io.github.avoracore.avoraroads.traffic.RoadSignBlock;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;

public final class AvoraRoadsClient {
    private AvoraRoadsClient() {}

    public static void init(IEventBus bus) {
        bus.addListener(AvoraRoadsClient::tints);
        // Which model a stack shows: the item models list one per height and per sign.
        bus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            ModRegistry.SURFACE_ITEMS.values().forEach(i -> ItemProperties.register(i.get(), new ResourceLocation(AvoraRoads.MODID, "height"),
                    (stack, level, holder, seed) -> ModRegistry.HEIGHT.getOrDefault(stack, 16) / 16F));
            ItemProperties.register(ModRegistry.ROAD_SIGN.get().asItem(), new ResourceLocation(AvoraRoads.MODID, "sign"),
                    (stack, level, holder, seed) -> RoadSignBlock.selected(stack).ordinal() / 1024F);
        }));
        bus.addListener((ModelEvent.ModifyBakingResult e) -> ModRegistry.BLOCKS.getEntries().forEach(b -> b.get().getStateDefinition().getPossibleStates()
                .forEach(s -> e.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(s),
                        (id, model) -> BlockModels.wrap(s, model, Material::sprite)))));
        MinecraftForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> Tooltips.append(e.getItemStack(), e.getToolTip()));
        bus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            ModRegistry.MENUS.values().forEach(m -> MenuScreens.register(m.get(), MachineScreen::new));
            MenuScreens.register(ModRegistry.SIGNAL_CONTROLLER_MENU.get(), SignalControllerScreen::new);
            MenuScreens.register(ModRegistry.PAINT_ROLLER_MENU.get(), PaintRollerScreen::new);
            MenuScreens.register(ModRegistry.ROAD_SIGN_MENU.get(), RoadSignScreen::new);
        }));
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(ModRegistry.POLE_SIGN_BE.get(), PoleSignRenderer::new));
    }

    private static void tints(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, index) -> level != null && pos != null ? BiomeColors.getAverageGrassColor(level, pos) : GrassColor.getDefaultColor(),
                ModRegistry.SURFACES.get(Surface.GRASS).get());
    }
}
