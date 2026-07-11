package com.thebeyond.isleweaver.compat.legendary_monsters;

import com.thebeyond.api.worldgen.BeyondForeignStructureProfiles;
import com.thebeyond.api.worldgen.StructureIntegrationProfile;
import com.thebeyond.api.worldgen.StructureIntegrationProfile.Anchor;
import com.thebeyond.isleweaver.Isleweaver;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

public final class LegendaryMonstersProfiles {
    private static final String MOD = "legendary_monsters";

    private LegendaryMonstersProfiles() {}

    public static void register() {
        if (!ModList.get().isLoaded(MOD)) return;

        BeyondForeignStructureProfiles.register(
                ResourceLocation.fromNamespaceAndPath(MOD, "space_station"),
                StructureIntegrationProfile.builder(Anchor.FLOATING).build());

        Isleweaver.LOGGER.debug("[Isleweaver] Registered Legendary Monsters End structure integration profiles "
                + "(space_station FLOATING; shulker_tower + ancient_tower_remains auto-hosted distributed).");
    }
}
