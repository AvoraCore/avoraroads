// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads;

import io.github.avoracore.avoraroads.gametest.SurfaceGameTests;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(AvoraRoads.MODID)
public class AvoraRoads {
    public static final String MODID = "avoraroads";

    public AvoraRoads(IEventBus modEventBus) {
        ModRegistry.register(modEventBus);
        SurfaceGameTests.register(modEventBus);
    }
}
