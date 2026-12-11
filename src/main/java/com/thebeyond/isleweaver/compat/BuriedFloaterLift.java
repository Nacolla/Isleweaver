package com.thebeyond.isleweaver.compat;

import com.mojang.datafixers.util.Either;
import com.thebeyond.api.worldgen.BeyondTerrainState;
import com.thebeyond.common.worldgen.BeyondEndChunkGenerator;
import com.thebeyond.isleweaver.Isleweaver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntPredicate;

// The 3D biome check passes in an island's rock as well as in the air near it, so a floater may start buried
public final class BuriedFloaterLift {
    private static final TagKey<Structure> LIFT_WHEN_BURIED = TagKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Isleweaver.MODID, "lift_when_buried"));
    private static final int STRIDE = 2;
    private static final int MAX_ROCK_PERCENT = 5;
    private static final int CLEARANCE = 18;
    private static final int MAX_LIFT = 96;

    private static final boolean TRACE = Boolean.getBoolean("isleweaver.traceLift");
    private static final AtomicBoolean WARNED = new AtomicBoolean();

    private record Lift(String outcome, int dy, int rockPercent, int clearPercent, int room) {}

    private BuriedFloaterLift() {}

    public static Optional<Structure.GenerationStub> settle(Structure structure, Structure.GenerationContext context,
                                                            Optional<Structure.GenerationStub> found) {
        if (found.isEmpty() || !(context.chunkGenerator() instanceof BeyondEndChunkGenerator generator)
                || !BeyondTerrainState.isActive()) return found;
        if (!context.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(structure).is(LIFT_WHEN_BURIED)) {
            return found;
        }
        Structure.GenerationStub stub = found.get();
        BlockPos start = stub.position();
        BiomeSource biomes = generator.getBiomeSource();
        Climate.Sampler sampler = context.randomState().sampler();
        int qx = QuartPos.fromBlock(start.getX());
        int qz = QuartPos.fromBlock(start.getZ());
        IntPredicate inBiome = qy -> context.validBiome().test(biomes.getNoiseBiome(qx, qy, qz, sampler));
        if (!inBiome.test(QuartPos.fromBlock(start.getY()))) return found;
        StructurePiecesBuilder builder = stub.getPiecesBuilder();
        // the start keeps its height, so the biome check still reads the island under the lifted pieces
        Optional<Structure.GenerationStub> kept = Optional.of(new Structure.GenerationStub(start, Either.right(builder)));
        if (builder.isEmpty()) return kept;
        BoundingBox box = builder.getBoundingBox();
        long t0 = System.nanoTime();
        Lift lift;
        try {
            generator.computeNoisesIfNotPresent(context.randomState());
            lift = lift(box, start.getY(), context.heightAccessor().getMaxBuildHeight() - 1, inBiome);
        } catch (Throwable t) {
            if (WARNED.compareAndSet(false, true)) {
                Isleweaver.LOGGER.warn("[Isleweaver] The Beyond's terrain could not be read around a buried floater, "
                        + "it keeps its height: {}", t.toString());
            }
            return kept;
        }
        if (TRACE) {
            Isleweaver.LOGGER.info("[Isleweaver][Lift] {} chunk=[{},{}] start={},{},{} box={},{},{},{},{},{} rock {}% -> {} {} "
                            + "clear {}% room {} {}us",
                    context.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure), context.chunkPos().x,
                    context.chunkPos().z, start.getX(), start.getY(), start.getZ(), box.minX(), box.minY(), box.minZ(),
                    box.maxX(), box.maxY(), box.maxZ(), lift.rockPercent(), lift.outcome(), lift.dy(), lift.clearPercent(),
                    lift.room(), (System.nanoTime() - t0) / 1000);
        }
        if (lift.dy() > 0) builder.offsetPiecesVertically(lift.dy());
        return kept;
    }

    // The lowest clean height with a clear gap below, else the highest clean one, while the start still passes its biome
    private static Lift lift(BoundingBox box, int startY, int maxY, IntPredicate inBiome) {
        int columns = ((box.maxX() - box.minX()) / STRIDE + 1) * ((box.maxZ() - box.minZ()) / STRIDE + 1);
        int height = box.getYSpan();
        int reach = Math.min(MAX_LIFT, maxY - box.maxY());
        int lo = box.minY() + 1 - CLEARANCE;
        int hi = box.maxY() + Math.max(reach, 0);
        int[] rows = new int[hi - lo + 1];
        countSolid(box, lo, rows, box.minY(), box.maxY());
        int rock = 0;
        for (int y = box.minY(); y <= box.maxY(); y++) rock += rows[y - lo];
        int rockPercent = rock * 100 / (columns * height);
        if (rock * 100 <= MAX_ROCK_PERCENT * columns * height) return new Lift("clean", 0, rockPercent, -1, 0);

        countSolid(box, lo, rows, lo, box.minY() - 1, box.maxY() + 1, hi);
        int[] prefix = new int[rows.length + 1];
        for (int i = 0; i < rows.length; i++) prefix[i + 1] = prefix[i] + rows[i];
        int room = 0;
        for (int qy = QuartPos.fromBlock(startY + 1); room < reach && inBiome.test(qy); qy++) {
            room = Math.min(reach, QuartPos.toBlock(qy) + 3 - startY);
        }
        int top = 0;
        int topClear = -1;
        for (int dy = 1; dy <= room; dy++) {
            int boxRock = prefix[box.maxY() + dy - lo + 1] - prefix[box.minY() + dy - lo];
            if (boxRock * 100 > MAX_ROCK_PERCENT * columns * height) continue;
            int clear = prefix[box.minY() + dy - lo] - prefix[box.minY() + dy - CLEARANCE - lo];
            int clearPercent = clear * 100 / (columns * CLEARANCE);
            if (clear * 100 <= MAX_ROCK_PERCENT * columns * CLEARANCE) {
                return new Lift("lift", dy, rockPercent, clearPercent, room);
            }
            top = dy;
            topClear = clearPercent;
        }
        return new Lift(top > 0 ? "top" : "stays", top, rockPercent, topClear, room);
    }

    private static void countSolid(BoundingBox box, int lo, int[] rows, int... bands) {
        BeyondEndChunkGenerator.ColumnScratch scratch = BeyondEndChunkGenerator.getColumnScratch();
        for (int x = box.minX(); x <= box.maxX(); x += STRIDE) {
            for (int z = box.minZ(); z <= box.maxZ(); z += STRIDE) {
                BeyondEndChunkGenerator.initColumnScratch(x, z, (float) Math.sqrt((double) x * x + (double) z * z), scratch);
                for (int b = 0; b < bands.length; b += 2) {
                    for (int y = bands[b]; y <= bands[b + 1]; y++) {
                        if (BeyondEndChunkGenerator.isSolidTerrainScratch(y, scratch)) rows[y - lo]++;
                    }
                }
            }
        }
    }
}
