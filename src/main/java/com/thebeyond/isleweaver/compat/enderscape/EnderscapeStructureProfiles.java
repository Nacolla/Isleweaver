package com.thebeyond.isleweaver.compat.enderscape;

import com.thebeyond.api.worldgen.BeyondForeignStructureProfiles;
import com.thebeyond.isleweaver.Isleweaver;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

public final class EnderscapeStructureProfiles {

    private static final String MOD = "enderscape";

    private EnderscapeStructureProfiles() {}

    public static void register() {
        if (!ModList.get().isLoaded(MOD)) return;
        BeyondForeignStructureProfiles.markBasePedestal(
                ResourceLocation.fromNamespaceAndPath(MOD, "end_city"));
        Isleweaver.LOGGER.debug("[Isleweaver] Enderscape End City gets a base pedestal under its own platform.");
    }
}
