// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads;

import io.github.avoracore.avoraroads.client.AvoraRoadsClient;
import io.github.avoracore.avoraroads.gametest.SurfaceGameTests;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(AvoraRoads.MODID)
public class AvoraRoads {
    public static final String MODID = "avoraroads";

    public AvoraRoads() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModRegistry.register(modEventBus);
        SurfaceGameTests.register(modEventBus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            AvoraRoadsClient.init(modEventBus);
        }
    }
}
