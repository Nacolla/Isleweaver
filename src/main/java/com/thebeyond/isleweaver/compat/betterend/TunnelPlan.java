package com.thebeyond.isleweaver.compat.betterend;

import com.thebeyond.isleweaver.Isleweaver;
import com.thebeyond.isleweaver.mixin.betterend.CarvingMaskAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

// neighbours may write into a chunk before it digs and leave flat walls on its border, so its cells are drawn on bare terrain
public final class TunnelPlan {
    public static final ResourceLocation TUNNEL = ResourceLocation.fromNamespaceAndPath("betterend", "tunel_cave");
    public static final TagKey<Block> ROCK = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("wover", "surfaces/end/stones"));
    public static final boolean DEBUG = Boolean.getBoolean("isleweaver.debug.tunnel");
    private static final TagKey<Biome> END_LAND = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("wover", "is_end/land"));
    // no liquid carver has existed since 1.18, and this mask is saved with the unfinished chunk
    private static final GenerationStep.Carving PLAN = GenerationStep.Carving.LIQUID;
    private static final int REACH = 8;
    private static final float SHUT = 0.3F;
    private static final int MAX_CACHED = 8192;
    private static final Map<ServerLevel, Map<Long, Boolean>> RUNS = Collections.synchronizedMap(new WeakHashMap<>());

    private TunnelPlan() {}

    public interface Drawer {
        Set<BlockPos> isleweaver$draw(WorldGenLevel level, BlockPos corner);
    }

    public static void draw(WorldGenRegion region, ChunkAccess chunk) {
        if (!LakeLayer.isBeyond(region) || !(chunk instanceof ProtoChunk proto)
                || !(BuiltInRegistries.FEATURE.get(TUNNEL) instanceof Drawer drawer)) return;
        ChunkPos at = chunk.getPos();
        if (!runs(region.getLevel(), at.x, at.z)) return;
        // the noise runs in parallel, and without this its threads would work out the same neighbour twice
        ChunkPos.rangeClosed(at, 1).forEach(near -> runs(region.getLevel(), near.x, near.z));
        Set<BlockPos> cells = drawer.isleweaver$draw(region, at.getWorldPosition());
        CarvingMask plan = proto.getOrCreateCarvingMask(PLAN);
        cells.forEach(pos -> plan.set(pos.getX(), pos.getY(), pos.getZ()));
    }

    public static boolean drawing(WorldGenLevel level, BlockPos pos) {
        return LakeLayer.isBeyond(level) && !level.getChunk(pos).getPersistedStatus().isOrAfter(ChunkStatus.CARVERS);
    }

    public static CarvingMask take(ChunkAccess chunk) {
        if (!(chunk instanceof ProtoChunk proto)) return null;
        CarvingMask plan = proto.getCarvingMask(PLAN);
        if (plan != null) proto.setCarvingMask(PLAN, null);
        return plan;
    }

    // rock a feature lays across the border would also have filled a tunnel dug before it, so the neighbour no longer digs there
    public static void release(WorldGenRegion region, Set<BlockPos> filled) {
        int released = 0;
        for (BlockPos pos : filled) {
            if (region.isOutsideBuildHeight(pos) || region.getCenter().getChessboardDistance(new ChunkPos(pos)) > 1) continue;
            ChunkAccess chunk = region.getChunk(pos);
            if (chunk.getPersistedStatus() != ChunkStatus.CARVERS || !(chunk instanceof ProtoChunk proto)) continue;
            if (!(proto.getCarvingMask(PLAN) instanceof CarvingMaskAccessor plan)) continue;
            int index = plan.isleweaver$index(pos.getX(), pos.getY(), pos.getZ());
            if (DEBUG && plan.isleweaver$cells().get(index)) released++;
            plan.isleweaver$cells().clear(index);
        }
        if (released > 0) Isleweaver.LOGGER.info("[Isleweaver] a feature of chunk {} took {} cells from tunnel plans", region.getCenter(), released);
    }

    // decided from the seed alone, so every chunk gets the same answer about its neighbours in any generation order
    public static boolean runs(ServerLevel level, int cx, int cz) {
        Map<Long, Boolean> known = RUNS.computeIfAbsent(level, l -> new ConcurrentHashMap<>());
        long key = ChunkPos.asLong(cx, cz);
        Boolean hit = known.get(key);
        if (hit == null) {
            if (known.size() >= MAX_CACHED) known.clear();
            known.put(key, hit = decide(level, cx, cz));
        }
        return hit;
    }

    // lifts the noise past its 0.15 dig limit near a neighbour that digs nothing, so the tunnel tapers instead of ending flat
    public static float closing(ServerLevel level, int x, int z) {
        int cx = x >> 4, cz = z >> 4, lx = x & 15, lz = z & 15;
        int sx = lx < REACH ? -1 : 1, sz = lz < REACH ? -1 : 1;
        int gx = Math.min(lx, 15 - lx), gz = Math.min(lz, 15 - lz);
        double near = REACH;
        if (!runs(level, cx + sx, cz)) near = gx;
        if (!runs(level, cx, cz + sz)) near = Math.min(near, gz);
        if (!runs(level, cx + sx, cz + sz)) near = Math.min(near, Math.sqrt(gx * gx + gz * gz));
        return SHUT * (1F - (float) near / REACH);
    }

    private static boolean decide(ServerLevel level, int cx, int cz) {
        // the same chunks that Better End refuses, even far away where its int math overflows
        int x = cx << 4, z = cz << 4;
        if (x * x + z * z <= 2500 || (long) cx * cx + cz + cz < 256L) return false;
        PlacedFeature tunnel = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).get(TUNNEL);
        BiomeManager biomes = new BiomeManager(level::getUncachedNoiseBiome, BiomeManager.obfuscateSeed(level.getSeed()));
        for (int i = 0; i < 4; i++) {
            BlockPos column = new BlockPos(x + (i & 1) * 8, 0, z + (i >> 1) * 8);
            NoiseColumn rock = level.getChunkSource().getGenerator()
                    .getBaseColumn(column.getX(), column.getZ(), level, level.getChunkSource().randomState());
            boolean below = false;
            for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) {
                boolean here = !rock.getBlock(y).isAir();
                if (below && !here) {
                    BlockPos top = column.atY(y - 1);
                    if (biomes.getBiome(top).value().getGenerationSettings().hasFeature(tunnel) && cavesAround(biomes, top)) return true;
                }
                below = here;
            }
        }
        return false;
    }

    // the same four spots that Better End's biomeMissingCaves reads
    private static boolean cavesAround(BiomeManager biomes, BlockPos pos) {
        return CaveFlag.of(biomes.getBiome(pos)) && CaveFlag.of(biomes.getBiome(pos.offset(-16, 0, 0)))
                && CaveFlag.of(biomes.getBiome(pos.offset(0, 0, -16))) && CaveFlag.of(biomes.getBiome(pos.offset(-16, 0, -16)));
    }

    private static final class CaveFlag {
        private static final Method DATA = find("org.betterx.wover.biome.api.BiomeManager", "biomeDataForHolder", Holder.class);
        private static final Method HAS_CAVES = find("org.betterx.betterend.world.biome.EndBiome", "hasCaves");

        private static Method find(String owner, String name, Class<?>... args) {
            try {
                return Class.forName(owner).getMethod(name, args);
            } catch (ReflectiveOperationException e) {
                Isleweaver.LOGGER.warn("[Isleweaver] {}.{} not found, tunnels ignore the caves flag of Better End biomes", owner, name);
                return null;
            }
        }

        private static boolean of(Holder<Biome> biome) {
            if (DATA == null || HAS_CAVES == null || !biome.is(END_LAND)) return true;
            try {
                Object data = DATA.invoke(null, biome);
                return !HAS_CAVES.getDeclaringClass().isInstance(data) || (boolean) HAS_CAVES.invoke(data);
            } catch (ReflectiveOperationException e) {
                return true;
            }
        }
    }
}
