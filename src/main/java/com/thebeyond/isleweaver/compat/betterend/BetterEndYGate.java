package com.thebeyond.isleweaver.compat.betterend;

import com.thebeyond.api.worldgen.BeyondTerrainState;

public final class BetterEndYGate {
    private BetterEndYGate() {}

    public static int passGate(int originalSurfaceY) {
        return BeyondTerrainState.isActive() ? 64 : originalSurfaceY;
    }

    public static int dimFloor(int original) {
        return BeyondTerrainState.isActive() ? BeyondTerrainState.getDimMinY() : original;
    }

    public static int dimRelative(int original) {
        return BeyondTerrainState.isActive() ? BeyondTerrainState.getDimMinY() + original : original;
    }
}
