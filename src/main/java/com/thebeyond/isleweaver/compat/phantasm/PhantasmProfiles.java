package com.thebeyond.isleweaver.compat.phantasm;

import com.thebeyond.api.worldgen.BeyondForeignStructureProfiles;
import com.thebeyond.api.worldgen.StructureIntegrationProfile;
import com.thebeyond.api.worldgen.StructureIntegrationProfile.Anchor;
import com.thebeyond.isleweaver.Isleweaver;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

public final class PhantasmProfiles {
    private static final String MOD = "phantasm";
    public static final ResourceLocation SHATTERED_TOWER = ResourceLocation.fromNamespaceAndPath(MOD, "shattered_tower");
    private static final int START_OVER_GROUND = 60;
    private static final int TOP_OVER_GROUND = 79;
    public static final int SHATTERED_TOWER_RISE = TOP_OVER_GROUND - START_OVER_GROUND;

    private PhantasmProfiles() {}

    public static void register() {
        if (!ModList.get().isLoaded(MOD)) return;

        BeyondForeignStructureProfiles.register(
                ResourceLocation.fromNamespaceAndPath(MOD, "obsidian_tower"),
                StructureIntegrationProfile.builder(Anchor.FLOATING)
                        .carve(false)
                        .selfHollowing(true)
                        .floatEnvelope(57)
                        .build());

        BeyondForeignStructureProfiles.register(
                SHATTERED_TOWER,
                StructureIntegrationProfile.builder(Anchor.FLOATING)
                        .carve(false)
                        .selfHollowing(true)
                        .floatEnvelope(SHATTERED_TOWER_RISE)
                        .build());

        Isleweaver.LOGGER.debug("[Isleweaver] Registered End's Phantasm End structure integration profiles (2).");
    }
}
