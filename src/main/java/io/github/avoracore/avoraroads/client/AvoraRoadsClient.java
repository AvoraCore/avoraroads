// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.ModRegistry;
import io.github.avoracore.avoraroads.block.Surface;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.GrassColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.minecraft.resources.ResourceLocation;

@Mod(value = AvoraRoads.MODID, dist = Dist.CLIENT)
public class AvoraRoadsClient {
    public AvoraRoadsClient(IEventBus bus) {
        bus.addListener(AvoraRoadsClient::tints);
        bus.addListener((RegisterRangeSelectItemModelPropertyEvent e) -> e.register(ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, "height"), HeightProperty.MAP_CODEC));
        bus.addListener((ModelEvent.ModifyBakingResult e) -> ModRegistry.BLOCKS.getEntries().forEach(b -> b.get().getStateDefinition().getPossibleStates()
                .forEach(s -> e.getBakingResult().blockStateModels().computeIfPresent(BlockModelShaper.stateToModelLocation(s),
                        (id, model) -> BlockModels.wrap(s, model, e.getTextureGetter())))));
        bus.addListener((RegisterSpriteSourceTypesEvent e) -> e.register(ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, "sharp_signs"), SignSprites.TYPE));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> Tooltips.append(e.getItemStack(), e.getToolTip()));
        bus.addListener((RegisterMenuScreensEvent e) -> {
            ModRegistry.MENUS.values().forEach(m -> e.register(m.get(), MachineScreen::new));
            e.register(ModRegistry.SIGNAL_CONTROLLER_MENU.get(), SignalControllerScreen::new);
            e.register(ModRegistry.PAINT_ROLLER_MENU.get(), PaintRollerScreen::new);
            e.register(ModRegistry.ROAD_SIGN_MENU.get(), RoadSignScreen::new);
        });
        bus.addListener((RegisterClientExtensionsEvent e) -> e.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, "block/tar_still");
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return ResourceLocation.fromNamespaceAndPath(AvoraRoads.MODID, "block/tar_flowing");
            }
        }, ModRegistry.TAR_TYPE.get()));
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(ModRegistry.POLE_SIGN_BE.get(), PoleSignRenderer::new));
    }

    private static void tints(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, index) -> level != null && pos != null ? BiomeColors.getAverageGrassColor(level, pos) : GrassColor.getDefaultColor(),
                ModRegistry.SURFACES.get(Surface.GRASS).get());
    }
}
