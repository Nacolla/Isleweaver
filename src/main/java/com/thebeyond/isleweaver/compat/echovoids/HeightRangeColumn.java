package com.thebeyond.isleweaver.compat.echovoids;

import com.thebeyond.common.worldgen.BeyondEndChunkGenerator;
import com.thebeyond.isleweaver.Isleweaver;
import com.thebeyond.isleweaver.mixin.enderscape.HeightRangePlacementAccessor;
import com.thebeyond.isleweaver.mixin.enderscape.PlacedFeatureAccessor;
import com.thebeyond.isleweaver.mixin.enderscape.UniformHeightAccessor;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.ScatteredOreFeature;
import net.minecraft.world.level.levelgen.heightproviders.UniformHeight;
import net.minecraft.world.level.levelgen.placement.CountOnEveryLayerPlacement;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RepeatingPlacement;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

// Echovoids and Enderscape chose heights for the vanilla End, so here they span the whole column with as many tries per height
public final class HeightRangeColumn {
    private static final int VANILLA_END_DEPTH = 128;
    private static final int VANILLA_END_TOP = 255;
    private static final ResourceLocation ENDERSCAPE_ISLAND =
            ResourceLocation.fromNamespaceAndPath("enderscape", "enderscape_island");

    private record Span(VerticalAnchor min, VerticalAnchor max, boolean relative, int reference) {}

    private record Targets(Map<PlacementModifier, Span> counts, Map<PlacementModifier, Span> ranges) {}

    private static final Targets NONE = new Targets(Map.of(), Map.of());

    private static volatile Targets targets = NONE;

    private HeightRangeColumn() {}

    public static void clear() {
        targets = NONE;
    }

    public static void apply(MinecraftServer server) {
        try {
            Registry<PlacedFeature> placed = server.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
            Map<PlacementModifier, Span> counts = new IdentityHashMap<>();
            Map<PlacementModifier, Span> ranges = new IdentityHashMap<>();
            Map<String, Map<String, List<String>>> byMod = new TreeMap<>();
            for (Map.Entry<ResourceKey<PlacedFeature>, PlacedFeature> entry : placed.entrySet()) {
                String mod = entry.getKey().location().getNamespace();
                if (!mod.equals("echovoids") && !mod.equals("enderscape")) continue;
                Feature<?> type = entry.getValue().feature().value().feature();
                if (type instanceof OreFeature || type instanceof ScatteredOreFeature) continue;
                String kind = mod.equals("echovoids") ? firstRange(entry.getValue(), counts, ranges)
                        : lastRange(entry.getValue(), type, counts, ranges);
                if (kind == null) continue;
                byMod.computeIfAbsent(mod, m -> new TreeMap<>())
                        .computeIfAbsent(kind, k -> new ArrayList<>()).add(entry.getKey().location().getPath());
            }
            byMod.values().forEach(kinds -> kinds.values().forEach(Collections::sort));
            targets = ranges.isEmpty() ? NONE
                    : new Targets(Collections.unmodifiableMap(counts), Collections.unmodifiableMap(ranges));
            for (String mod : List.of("echovoids", "enderscape")) {
                if (!ModList.get().isLoaded(mod)) continue;
                String name = mod.equals("echovoids") ? "Echovoids" : "Enderscape";
                Map<String, List<String>> kinds = byMod.get(mod);
                if (kinds == null) {
                    Isleweaver.LOGGER.warn("[Isleweaver] No {} height ranges found, they keep the vanilla End tuning", name);
                } else {
                    Isleweaver.LOGGER.info("[Isleweaver] {} height ranges spread over the Beyond column: {}", name, kinds);
                }
            }
        } catch (Throwable t) {
            clear();
            Isleweaver.LOGGER.warn("[Isleweaver] Height range scan failed, Echovoids and Enderscape keep their tuning", t);
        }
    }

    private static String firstRange(PlacedFeature feature, Map<PlacementModifier, Span> counts,
                                     Map<PlacementModifier, Span> ranges) {
        PlacementModifier count = null;
        for (PlacementModifier modifier : feature.placement()) {
            if (modifier instanceof RepeatingPlacement) {
                count = modifier;
            } else if (modifier instanceof HeightRangePlacement range) {
                return register(count, range, counts, ranges);
            }
        }
        return null;
    }

    // Enderscape sets some heights twice, so the last range is the real one
    private static String lastRange(PlacedFeature feature, Feature<?> type, Map<PlacementModifier, Span> counts,
                                    Map<PlacementModifier, Span> ranges) {
        List<PlacementModifier> list = feature.placement();
        if (list.stream().anyMatch(modifier -> modifier instanceof CountOnEveryLayerPlacement)) return null;
        int at = list.size() - 1;
        while (at >= 0 && !(list.get(at) instanceof HeightRangePlacement)) at--;
        if (at < 0) return null;
        // sky islands are terrain, so spreading them would stamp end stone cones through the islands of every layer
        if (ENDERSCAPE_ISLAND.equals(BuiltInRegistries.FEATURE.getKey(type))) return "left as is";
        HeightRangePlacement range = (HeightRangePlacement) list.get(at);
        for (int i = at - 1; i >= 0; i--) {
            if (list.get(i) instanceof RepeatingPlacement count) return register(count, range, counts, ranges);
        }
        PlacementModifier batch = CountPlacement.of(1);
        String kind = register(batch, range, counts, ranges);
        if (kind.equals("left as is")) return kind;
        List<PlacementModifier> repeated = new ArrayList<>(list);
        repeated.add(at, batch);
        ((PlacedFeatureAccessor) (Object) feature).isleweaver$setPlacement(List.copyOf(repeated));
        return kind + ", repeated";
    }

    public static int scale(Object modifier, int count, PlacementContext context, RandomSource random) {
        Targets t = targets;
        if (t == NONE || !(context.generator() instanceof BeyondEndChunkGenerator)) return count;
        Span span = t.counts().get(modifier);
        if (span == null) return count;
        int bottom = context.getMinBuildHeight();
        int top = context.getLevel().getMaxBuildHeight() - 1;
        int low = low(span, bottom, top);
        int high = high(span, bottom, top);
        int reference = reference(span, context);
        if (high < low || reference <= 0) return count;
        double scaled = count * (double) (high - low + 1) / reference;
        int whole = (int) scaled;
        double rest = scaled - whole;
        return rest > 0 && random.nextDouble() < rest ? whole + 1 : whole;
    }

    public static int sample(Object modifier, RandomSource random, WorldGenerationContext frame) {
        Targets t = targets;
        if (t == NONE || !(frame instanceof PlacementContext context)
                || !(context.generator() instanceof BeyondEndChunkGenerator)) {
            return Integer.MIN_VALUE;
        }
        Span span = t.ranges().get(modifier);
        if (span == null) return Integer.MIN_VALUE;
        int bottom = context.getMinBuildHeight();
        int top = context.getLevel().getMaxBuildHeight() - 1;
        int low = low(span, bottom, top);
        int high = high(span, bottom, top);
        if (high < low || reference(span, context) <= 0) return Integer.MIN_VALUE;
        return Mth.randomBetweenInclusive(random, low, high);
    }

    private static String register(PlacementModifier count, HeightRangePlacement range,
                                   Map<PlacementModifier, Span> counts, Map<PlacementModifier, Span> ranges) {
        if (count == null || !(((HeightRangePlacementAccessor) range).isleweaver$getHeight() instanceof UniformHeight uniform)) {
            return "left as is";
        }
        VerticalAnchor min = ((UniformHeightAccessor) uniform).isleweaver$getMinInclusive();
        VerticalAnchor max = ((UniformHeightAccessor) uniform).isleweaver$getMaxInclusive();
        int vanillaMin = vanillaY(min);
        int vanillaMax = vanillaY(max);
        if (vanillaMin == Integer.MIN_VALUE || vanillaMax == Integer.MIN_VALUE) return "left as is";
        boolean relative = !(min instanceof VerticalAnchor.Absolute) && !(max instanceof VerticalAnchor.Absolute);
        boolean full = VerticalAnchor.bottom().equals(min) && VerticalAnchor.top().equals(max);
        // a partial range keeps the density it already had under the Beyond, which matched the vanilla End
        int reference = full ? VANILLA_END_DEPTH
                : relative ? 0 : Math.min(vanillaMax, VANILLA_END_TOP) - Math.max(vanillaMin, 0) + 1;
        if (!relative && reference <= 0) return "left as is";
        Span span = new Span(min, max, relative, reference);
        counts.put(count, span);
        ranges.put(range, span);
        return full ? "full" : relative ? "partial" : "whole column";
    }

    private static int reference(Span span, PlacementContext context) {
        return span.reference() > 0 ? span.reference() : span.max().resolveY(context) - span.min().resolveY(context) + 1;
    }

    private static int low(Span span, int bottom, int top) {
        return span.relative() ? columnY(span.min(), bottom, top) : bottom;
    }

    private static int high(Span span, int bottom, int top) {
        return span.relative() ? columnY(span.max(), bottom, top) : top;
    }

    private static int columnY(VerticalAnchor anchor, int bottom, int top) {
        return anchor instanceof VerticalAnchor.BelowTop t ? top - t.offset()
                : bottom + ((VerticalAnchor.AboveBottom) anchor).offset();
    }

    private static int vanillaY(VerticalAnchor anchor) {
        if (anchor instanceof VerticalAnchor.Absolute a) return a.y();
        if (anchor instanceof VerticalAnchor.AboveBottom b) return b.offset();
        if (anchor instanceof VerticalAnchor.BelowTop t) return VANILLA_END_DEPTH - 1 - t.offset();
        return Integer.MIN_VALUE;
    }
}
