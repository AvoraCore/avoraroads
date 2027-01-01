// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads;

import io.github.avoracore.avoraroads.gametest.SurfaceGameTests;
import io.github.avoracore.avoraroads.planner.RoadBuilder;
import io.github.avoracore.avoraroads.planner.RoadPlannerNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(AvoraRoads.MODID)
public class AvoraRoads {
    public static final String MODID = "avoraroads";

    public AvoraRoads(IEventBus modEventBus) {
        ModRegistry.register(modEventBus);
        SurfaceGameTests.register(modEventBus);
        modEventBus.addListener(RoadPlannerNetwork::register);
        NeoForge.EVENT_BUS.addListener(RoadBuilder::tick);
        NeoForge.EVENT_BUS.addListener(RoadBuilder::stopping);
        NeoForge.EVENT_BUS.addListener(RoadBuilder::stopped);
    }
}
