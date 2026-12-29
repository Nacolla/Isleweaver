package com.thebeyond.isleweaver.compat;

import com.google.common.base.Suppliers;
import com.google.common.collect.ImmutableSet;
import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.thebeyond.isleweaver.Isleweaver;
import com.thebeyond.isleweaver.IsleweaverConfig;
import com.thebeyond.isleweaver.compat.wover.WoverFallback;
import com.thebeyond.util.VoronoiNoise;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.*;

// only runs without the Beyond's terrain, where its biomes get a share of the End that another mod or the game makes
public final class EndBiomeInjector {

    private static final String BEYOND_NAMESPACE = "the_beyond";
    private static final int BOTTOM_LAYER_HEIGHT = 10;
    private static final List<ResourceLocation> END_TAGS = List.of(
            ResourceLocation.withDefaultNamespace("is_end"),
            ResourceLocation.fromNamespaceAndPath("c", "is_end"));
    private static final List<ResourceKey<Biome>> LAND_ZONES = List.of(
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "fumarole_uplands")),
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "attracta_expanse")),
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "peer_lands")),
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "lustrous_echoes")),
            ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "chestral_hollows")));

    private static final ResourceKey<Biome> ATTRACTA_EXPANSE = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "attracta_expanse"));
    private static final ResourceKey<Biome> PEER_LANDS = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "peer_lands"));
    private static final ResourceKey<Biome> THE_PATHS = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "the_paths"));
    private static final TagKey<Biome> BEYOND_DISABLED = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "disabled_biomes"));
    private static final ResourceKey<Biome> TRUE_VOID = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "true_void"));
    private static final ResourceKey<Biome> FUMAROLE_UPLANDS = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "fumarole_uplands"));
    private static final ResourceKey<Biome> LUSTROUS_ECHOES = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "lustrous_echoes"));
    private static final ResourceKey<Biome> CHESTRAL_HOLLOWS = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(BEYOND_NAMESPACE, "chestral_hollows"));
    private static final ResourceKey<Biome> ENDERSCAPE_VOID_DEPTHS = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("enderscape", "void_depths"));

    public static volatile VanillaEndHolders vanillaEndHolders;

    private EndBiomeInjector() {}

    public static class VanillaEndHolders {
        private static final double ZONE_SIZE = 320.0;
        private static final int SAMPLE_REACH = 2048;
        private static final int SAMPLE_STEP = 64;

        public final BiomeSource source;
        public final boolean behindWover;
        private final Holder<Biome> trueVoid;
        private final Holder<Biome> thePaths;
        private final int bottomLayerTop;
        private final List<Holder<Biome>> beyondZones;
        private volatile List<Holder<Biome>> zones;
        private volatile boolean observed;
        private volatile Thread observer;
        private final VoronoiNoise zoneNoise;

        public VanillaEndHolders(BiomeSource source, Holder<Biome> trueVoid, Holder<Biome> thePaths, int bottomLayerTop,
                                  List<Holder<Biome>> beyondZones, int providers, long seed, boolean behindWover) {
            this.source = source;
            this.trueVoid = trueVoid;
            this.thePaths = thePaths;
            this.bottomLayerTop = bottomLayerTop;
            this.behindWover = behindWover;
            this.beyondZones = beyondZones;
            this.zones = shares(beyondZones, providers);
            this.zoneNoise = new VoronoiNoise(seed, (short) 0);
            // WorldWeaver keeps its land biomes in its own source around this one, so sampling this one would miss them
            this.observed = behindWover;
        }

        public boolean observing() {
            return observer == Thread.currentThread();
        }

        public Holder<Biome> replacing(Holder<Biome> original, int x, int y, int z, Climate.Sampler sampler) {
            boolean islets = original.is(Biomes.SMALL_END_ISLANDS);
            boolean land = original.is(Biomes.END_HIGHLANDS) || original.is(Biomes.END_MIDLANDS)
                    || original.is(Biomes.END_BARRENS);
            return islets || land ? pick(x, y, z, sampler, islets) : null;
        }

        public Holder<Biome> pick(int x, int y, int z, Climate.Sampler sampler, boolean islets) {
            int blockX = QuartPos.toBlock(x);
            int blockZ = QuartPos.toBlock(z);
            int sectionX = SectionPos.blockToSectionCoord(blockX);
            int sectionZ = SectionPos.blockToSectionCoord(blockZ);
            boolean centralIsland = (long) sectionX * sectionX + (long) sectionZ * sectionZ <= 4096L;
            if (centralIsland) return null;
            if (QuartPos.toBlock(y) < bottomLayerTop) return thePaths;
            if (islets) {
                // vanilla picks its biomes from the erosion at the chunk's centre, so True Void reads it at the same spot
                double erosion = sampler.erosion().compute(
                        new DensityFunction.SinglePointContext((sectionX * 2 + 1) * 8, 0, (sectionZ * 2 + 1) * 8));
                return erosion < -0.35 ? trueVoid : null;
            }
            observe(sampler);
            return zoneAt(blockX, blockZ);
        }

        private void observe(Climate.Sampler sampler) {
            if (observed) return;
            synchronized (this) {
                if (observed) return;
                observer = Thread.currentThread();
                try {
                    Set<String> providers = landProviders(source, sampler);
                    zones = shares(beyondZones, providers.size());
                    Isleweaver.LOGGER.debug("[Isleweaver] Vanilla End land observed with {} other biome provider(s) {}, {} of {} zones left to them",
                            providers.size(), providers, zones.size() - beyondZones.size(), zones.size());
                } catch (Throwable t) {
                    Isleweaver.LOGGER.warn("[Isleweaver] Vanilla End land observation failed, keeping the tag estimate", t);
                } finally {
                    observer = null;
                    observed = true;
                }
            }
        }

        private static Set<String> landProviders(BiomeSource source, Climate.Sampler sampler) {
            Set<String> providers = new TreeSet<>();
            Map<String, String> owners = new HashMap<>();
            int qy = QuartPos.fromBlock(64);
            for (int qx = -SAMPLE_REACH; qx <= SAMPLE_REACH; qx += SAMPLE_STEP) {
                for (int qz = -SAMPLE_REACH; qz <= SAMPLE_REACH; qz += SAMPLE_STEP) {
                    int sectionX = SectionPos.blockToSectionCoord(QuartPos.toBlock(qx));
                    int sectionZ = SectionPos.blockToSectionCoord(QuartPos.toBlock(qz));
                    if ((long) sectionX * sectionX + (long) sectionZ * sectionZ <= 4096L) continue;
                    double erosion = sampler.erosion().compute(new DensityFunction.SinglePointContext(
                            (sectionX * 2 + 1) * 8, QuartPos.toBlock(qy), (sectionZ * 2 + 1) * 8));
                    if (erosion < -0.21875) continue;
                    source.getNoiseBiome(qx, qy, qz, sampler).unwrapKey()
                            .map(key -> key.location().getNamespace())
                            .filter(ns -> !ns.equals("minecraft") && !ns.equals(BEYOND_NAMESPACE))
                            .ifPresent(ns -> providers.add(owners.computeIfAbsent(ns, EndBiomeInjector::owner)));
                }
            }
            return providers;
        }

        private Holder<Biome> zoneAt(int blockX, int blockZ) {
            List<Holder<Biome>> current = zones;
            long id = zoneNoise.getCell(blockX, blockZ, 1.0 / ZONE_SIZE).cellId();
            return current.get((int) Math.floorMod((id * 0x9E3779B97F4A7C15L) >>> 33, (long) current.size()));
        }
    }

    private static List<Holder<Biome>> shares(List<Holder<Biome>> beyondZones, int providers) {
        List<Holder<Biome>> zones = new ArrayList<>();
        for (int i = Math.max(1, beyondZones.size() * providers); i > 0; i--) zones.add(null);
        zones.addAll(beyondZones);
        return zones;
    }

    private static String owner(String namespace) {
        IModFileInfo own = ModList.get().getModFileById(namespace);
        if (own != null) return own.getFile().getFilePath().getFileName().toString();
        for (IModFileInfo info : ModList.get().getModFiles()) {
            Path biomes = info.getFile().findResource("data", namespace, "worldgen", "biome");
            if (biomes != null && Files.isDirectory(biomes)) return info.getFile().getFilePath().getFileName().toString();
        }
        return namespace;
    }

    public static void injectBiomes(MinecraftServer server) {
        RegistryAccess registryAccess = server.registryAccess();

        Registry<LevelStem> dimensions = registryAccess.registryOrThrow(Registries.LEVEL_STEM);
        LevelStem endStem = dimensions.get(LevelStem.END);
        if (endStem == null) {
            Isleweaver.LOGGER.warn("[Isleweaver] End dimension stem not found in registry, skipping biome injection");
            return;
        }

        BiomeSource outer = endStem.generator().getBiomeSource();
        BiomeSource biomeSource = WoverFallback.unwrap(outer);
        Set<ResourceKey<Biome>> off = disabledBeyondBiomes(registryAccess.registryOrThrow(Registries.BIOME));

        if (biomeSource instanceof MultiNoiseBiomeSource multiNoise && !isFlat(multiNoise)) {
            injectIntoMultiNoise(multiNoise, registryAccess, off);
        } else if (biomeSource instanceof TheEndBiomeSource || biomeSource instanceof MultiNoiseBiomeSource) {
            setupVanillaEnd(biomeSource, registryAccess, endStem.type().value().minY() + BOTTOM_LAYER_HEIGHT,
                    server.getWorldData().worldGenOptions().seed(), off, biomeSource != outer);
        } else {
            Isleweaver.LOGGER.warn("[Isleweaver] End biome source is {} (unhandled type), Beyond biomes will not generate in this End",
                    biomeSource.getClass().getName());
        }
    }

    private static Set<ResourceKey<Biome>> disabledBeyondBiomes(Registry<Biome> registry) {
        List<ResourceKey<Biome>> injected = new ArrayList<>(LAND_ZONES);
        injected.add(TRUE_VOID);
        injected.add(THE_PATHS);
        Set<ResourceKey<Biome>> off = new LinkedHashSet<>();
        registry.getTag(BEYOND_DISABLED).ifPresent(set -> set.forEach(h -> h.unwrapKey().ifPresent(off::add)));
        for (String raw : IsleweaverConfig.DISABLED_END_BIOMES.get()) {
            String entry = raw.trim();
            ResourceLocation id = ResourceLocation.tryParse(entry);
            if (entry.equals(BEYOND_NAMESPACE + ":*")) off.addAll(injected);
            else if (id != null) off.add(ResourceKey.create(Registries.BIOME, id));
        }
        off.retainAll(injected);
        if (!off.isEmpty()) {
            Isleweaver.LOGGER.warn("[Isleweaver] Soup mode leaves out Beyond biomes turned off by disabledBiomes or {}, progression may break: {}",
                    BEYOND_DISABLED.location(), off.stream().map(ResourceKey::location).toList());
        }
        return off;
    }

    // a land box with a single continentalness cannot be cut into slices, because the first one would win everywhere
    private static boolean isFlat(MultiNoiseBiomeSource source) {
        return source.parameters.map(direct -> direct, preset -> preset.value().parameters()).values().stream()
                .filter(entry -> entry.getSecond().is(Biomes.END_HIGHLANDS)).map(entry -> entry.getFirst().continentalness())
                .anyMatch(cont -> cont.min() == cont.max());
    }

    private static void injectIntoMultiNoise(MultiNoiseBiomeSource multiNoise, RegistryAccess registryAccess,
                                             Set<ResourceKey<Biome>> off) {
        Registry<Biome> biomeRegistry = registryAccess.registryOrThrow(Registries.BIOME);

        Climate.ParameterList<Holder<Biome>> paramList = multiNoise.parameters
                .map(direct -> direct, preset -> preset.value().parameters());

        List<Pair<Climate.ParameterPoint, Holder<Biome>>> merged = new ArrayList<>(paramList.values());

        int added = 0;
        added += splitBox(merged, biomeRegistry, off, Biomes.END_HIGHLANDS, FUMAROLE_UPLANDS, ATTRACTA_EXPANSE, LUSTROUS_ECHOES);
        added += splitBox(merged, biomeRegistry, off, Biomes.END_MIDLANDS, PEER_LANDS, CHESTRAL_HOLLOWS);
        added += splitBox(merged, biomeRegistry, off, Biomes.SMALL_END_ISLANDS, TRUE_VOID);
        added += splitBox(merged, biomeRegistry, off, ENDERSCAPE_VOID_DEPTHS, THE_PATHS);

        if (added == 0) return;

        multiNoise.parameters = Either.left(new Climate.ParameterList<>(merged));

        Set<Holder<Biome>> allBiomes = merged.stream()
                .map(Pair::getSecond)
                .distinct()
                .collect(ImmutableSet.toImmutableSet());
        ((BiomeSource) multiNoise).possibleBiomes = Suppliers.memoize(() -> allBiomes);

        Isleweaver.LOGGER.debug("[Isleweaver] Sliced {} Beyond biome band(s) into End MultiNoiseBiomeSource ({} entries total)",
                added, merged.size());
    }

    private static void setupVanillaEnd(BiomeSource biomeSource, RegistryAccess registryAccess, int bottomLayerTop, long seed,
                                        Set<ResourceKey<Biome>> off, boolean behindWover) {
        Registry<Biome> biomeRegistry = registryAccess.registryOrThrow(Registries.BIOME);

        Holder<Biome> trueV = off.contains(TRUE_VOID) ? null : biomeRegistry.getHolder(TRUE_VOID).orElse(null);
        Holder<Biome> paths = off.contains(THE_PATHS) ? null : biomeRegistry.getHolder(THE_PATHS).orElse(null);
        List<Holder<Biome>> beyondZones = new ArrayList<>();
        for (ResourceKey<Biome> key : LAND_ZONES) if (!off.contains(key)) biomeRegistry.getHolder(key).ifPresent(beyondZones::add);
        Set<String> otherProviders = foreignEndNamespaces(biomeRegistry, biomeSource);

        if (beyondZones.isEmpty() && trueV == null && paths == null) {
            Isleweaver.LOGGER.warn("[Isleweaver] No Beyond biomes left to inject (absent or all turned off), skipping vanilla End setup");
            return;
        }

        vanillaEndHolders = new VanillaEndHolders(biomeSource, trueV, paths, bottomLayerTop, beyondZones,
                otherProviders.size(), seed, behindWover);
        Isleweaver.LOGGER.debug("[Isleweaver] Vanilla End land estimated from tags for {} other biome provider(s) {}, {}",
                otherProviders.size(), otherProviders, behindWover ? "kept behind WorldWeaver" : "observed at the first land query");

        // a biome missing from this list gets no features or structures of its own, and /locate never finds it
        Set<Holder<Biome>> allBiomes = new HashSet<>(biomeSource.possibleBiomes());
        allBiomes.addAll(beyondZones);
        if (trueV != null) allBiomes.add(trueV);
        if (paths != null) allBiomes.add(paths);
        ImmutableSet<Holder<Biome>> finalBiomes = ImmutableSet.copyOf(allBiomes);
        biomeSource.possibleBiomes = Suppliers.memoize(() -> finalBiomes);

        Isleweaver.LOGGER.debug("[Isleweaver] Set up End biome injection by zones into {}",
                biomeSource.getClass().getSimpleName());
    }

    private static Set<String> foreignEndNamespaces(Registry<Biome> registry, BiomeSource source) {
        Set<String> namespaces = new TreeSet<>();
        for (ResourceLocation tag : END_TAGS) {
            registry.getTag(TagKey.create(Registries.BIOME, tag)).ifPresent(set -> set.forEach(h -> addForeign(namespaces, h)));
        }
        source.possibleBiomes().forEach(h -> addForeign(namespaces, h));
        return namespaces;
    }

    private static void addForeign(Set<String> out, Holder<Biome> biome) {
        biome.unwrapKey().map(k -> k.location().getNamespace())
                .filter(ns -> !ns.equals("minecraft") && !ns.equals(BEYOND_NAMESPACE))
                .map(EndBiomeInjector::owner)
                .ifPresent(out::add);
    }

    // cut along continentalness, because a cut by depth would stack the biomes on the same island
    @SafeVarargs
    private static int splitBox(List<Pair<Climate.ParameterPoint, Holder<Biome>>> merged,
                                Registry<Biome> registry, Set<ResourceKey<Biome>> off, ResourceKey<Biome> existingKey,
                                ResourceKey<Biome>... beyondKeys) {
        int idx = -1;
        for (int i = 0; i < merged.size(); i++) {
            if (merged.get(i).getSecond().is(existingKey)) { idx = i; break; }
        }
        if (idx < 0) {
            Isleweaver.LOGGER.debug("[Isleweaver] {} not in End parameter list, skipping split", existingKey.location());
            return 0;
        }

        List<Holder<Biome>> beyond = new ArrayList<>();
        for (ResourceKey<Biome> key : beyondKeys) {
            if (off.contains(key)) continue;
            Optional<Holder.Reference<Biome>> holder = registry.getHolder(key);
            if (holder.isPresent()) beyond.add(holder.get());
            else Isleweaver.LOGGER.warn("[Isleweaver] Biome {} not in registry, skipping split band", key.location());
        }
        if (beyond.isEmpty()) return 0;

        Climate.ParameterPoint point = merged.get(idx).getFirst();
        Holder<Biome> original = merged.get(idx).getSecond();
        Climate.Parameter cont = point.continentalness();
        float min = cont.min() / 10000.0F;
        float max = cont.max() / 10000.0F;
        int bands = beyond.size() + 1;
        float step = (max - min) / bands;

        merged.set(idx, Pair.of(withContinentalness(point, min, min + step), original));
        for (int b = 1; b < bands; b++) {
            float lo = min + step * b;
            float hi = (b == bands - 1) ? max : min + step * (b + 1);
            merged.add(Pair.of(withContinentalness(point, lo, hi), beyond.get(b - 1)));
        }
        return beyond.size();
    }

    private static Climate.ParameterPoint withContinentalness(Climate.ParameterPoint p, float min, float max) {
        return Climate.parameters(p.temperature(), p.humidity(), Climate.Parameter.span(min, max),
                p.erosion(), p.depth(), p.weirdness(), p.offset());
    }
}
