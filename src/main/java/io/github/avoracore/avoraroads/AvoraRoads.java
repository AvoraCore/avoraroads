// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads;

import net.fabricmc.api.ModInitializer;

public class AvoraRoads implements ModInitializer {
    public static final String MODID = "avoraroads";

    @Override
    public void onInitialize() {
        ModRegistry.register();
    }
}
