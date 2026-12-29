package com.thebeyond.isleweaver.compat;

import com.thebeyond.isleweaver.Isleweaver;
import com.thebeyond.isleweaver.compat.betterend.TunnelPlacement;
import com.thebeyond.isleweaver.compat.betterend.TunnelPlan;
import com.thebeyond.isleweaver.mixin.enderscape.PlacedFeatureAccessor;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPlatformFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CarvingMaskPlacement;
import net.minecraft.world.level.levelgen.placement.CountOnEveryLayerPlacement;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.EnvironmentScanPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// without a height a feature checks its biome at the bottom of the world, so the steps before the plants get a heightmap
public final class EndFeatureHeightmapFix {
    private EndFeatureHeightmapFix() {}

    private static final int FIRST_EXCLUDED_STEP = 9;

    private static final Map<PlacedFeature, List<PlacementModifier>> UNREGISTERED = new IdentityHashMap<>();

    public static void clear() {
        UNREGISTERED.forEach((pf, mods) -> ((PlacedFeatureAccessor) (Object) pf).isleweaver$setPlacement(mods));
        UNREGISTERED.clear();
    }

    public static void apply(MinecraftServer server) {
        RegistryAccess registryAccess = server.registryAccess();
        Registry<LevelStem> dimensions = registryAccess.registryOrThrow(Registries.LEVEL_STEM);
        LevelStem endStem = dimensions.get(LevelStem.END);
        if (endStem == null) return;
        BiomeSource endBiomeSource = endStem.generator().getBiomeSource();

        Set<PlacedFeature> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        int fixed = 0;
        for (Holder<Biome> biomeHolder : endBiomeSource.possibleBiomes()) {
            List<HolderSet<PlacedFeature>> steps = biomeHolder.value().getGenerationSettings().features();
            for (int step = 0; step < steps.size() && step < FIRST_EXCLUDED_STEP; step++) {
                for (Holder<PlacedFeature> pfHolder : steps.get(step)) {
                    PlacedFeature pf = pfHolder.value();
                    if (!visited.add(pf)) continue;
                    ResourceLocation id = pfHolder.unwrapKey().map(k -> k.location()).orElse(null);
                    if (injectHeightmapIfMissing(pf, id)) fixed++;
                }
            }
        }
        if (fixed > 0) {
            Isleweaver.LOGGER.debug(
                    "[Isleweaver] Injected MOTION_BLOCKING heightmap into {} structural End "
                            + "placed_feature(s) lacking a vertical placement (steps 0-8 only)", fixed);
        }
    }

    private static boolean injectHeightmapIfMissing(PlacedFeature pf, ResourceLocation id) {
        // spikes and the spawn platform have their own height, and a heightmap would give each spike one crystal per layer
        Feature<?> feature = pf.feature().value().feature();
        if (feature instanceof SpikeFeature || feature instanceof EndPlatformFeature) return false;

        List<PlacementModifier> mods = pf.placement();
        if (id == null && mods.isEmpty()) return false;
        int biomeFilterIdx = -1;
        boolean hasRarity = false;
        boolean hasCount = false;
        boolean hasBiomeFilter = false;
        for (int i = 0; i < mods.size(); i++) {
            PlacementModifier m = mods.get(i);
            if (m instanceof HeightmapPlacement || m instanceof HeightRangePlacement
                    || m instanceof EnvironmentScanPlacement || m instanceof CarvingMaskPlacement
                    || m instanceof CountOnEveryLayerPlacement) {
                return false;
            }
            if (m instanceof RarityFilter) hasRarity = true;
            if (m instanceof CountPlacement) hasCount = true;
            if (m instanceof BiomeFilter) {
                hasBiomeFilter = true;
                if (biomeFilterIdx < 0) biomeFilterIdx = i;
            }
        }
        // Phantasm's fallen star picks its own height in the sky, so a heightmap would place one star for every layer
        if (hasRarity && !hasCount && !hasBiomeFilter) {
            Isleweaver.LOGGER.debug("[Isleweaver][EndHeightmapFix] feature={} action=SKIP_SELF_SCATTER", id);
            return false;
        }
        if (hasRarity && !hasCount) {
            Isleweaver.LOGGER.debug("[Isleweaver][EndHeightmapFix] feature={} action=ANCHOR_BIOME_GATED_SCATTER", id);
        }
        List<PlacementModifier> updated = new ArrayList<>(mods.size() + 1);
        updated.addAll(mods);
        if (TunnelPlan.TUNNEL.equals(id)) {
            updated.removeIf(BiomeFilter.class::isInstance);
            updated.add(TunnelPlacement.INSTANCE);
        } else {
            int insertAt = biomeFilterIdx >= 0 ? biomeFilterIdx : updated.size();
            updated.add(insertAt, HeightmapPlacement.onHeightmap(Heightmap.Types.MOTION_BLOCKING));
        }
        if (id == null) UNREGISTERED.put(pf, mods);
        ((PlacedFeatureAccessor) (Object) pf).isleweaver$setPlacement(List.copyOf(updated));
        return true;
    }
}
