package com.thebeyond.isleweaver.compat.phantasm;

import com.thebeyond.api.worldgen.BeyondForeignStructureProfiles;
import com.thebeyond.api.worldgen.StructureIntegrationProfile;
import com.thebeyond.api.worldgen.StructureIntegrationProfile.Anchor;
import com.thebeyond.isleweaver.Isleweaver;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

public final class PhantasmProfiles {
    private static final String MOD = "phantasm";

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

        Isleweaver.LOGGER.debug("[Isleweaver] Registered End's Phantasm End structure integration profiles (1).");
    }
}
