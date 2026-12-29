package com.thebeyond.isleweaver.compat;

import com.thebeyond.api.event.BeyondTerrainPackAssembleEvent;
import net.minecraft.server.packs.repository.Pack;

import java.util.List;

public final class TerrainPack {
    private static final String NAME = "isleweaver_terrain";

    private TerrainPack() {}

    public static void contribute(BeyondTerrainPackAssembleEvent event) {
        Pack data = BoundsPackBuilder.build(NAME, "Isleweaver - data for the Beyond's terrain");
        if (data == null) return;
        BeyondTerrainPackAssembleEvent.Contribution bounds = event.resolveWinner();
        if (bounds == null) {
            event.contributeBoundsOverride(NAME, 0, data, "Attaching the data for the Beyond's terrain.");
        } else {
            event.contributeBoundsOverride(bounds.packName(), bounds.priority() + 1,
                    bounds.pack().withChildren(List.of(data)), bounds.logMessage());
        }
    }
}
