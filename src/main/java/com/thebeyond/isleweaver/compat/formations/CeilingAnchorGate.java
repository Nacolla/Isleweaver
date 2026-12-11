package com.thebeyond.isleweaver.compat.formations;

import com.mojang.datafixers.util.Either;
import com.thebeyond.api.worldgen.BeyondTerrain;
import com.thebeyond.api.worldgen.BeyondTerrainState;
import com.thebeyond.common.worldgen.BeyondEndChunkGenerator;
import com.thebeyond.isleweaver.Isleweaver;
import com.thebeyond.isleweaver.IsleweaverConfig;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2LongLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

// Formations would hang a network across several of the Beyond's island layers, so each layer is tried in turn, bottom up
public final class CeilingAnchorGate {
    private static final int COVER_CELL = 4;
    private static final int COVER_DOWN = 8;
    private static final int COVER_UP = 32;
    private static final double MAX_MEAN_DEVIATION = 4.0;
    // the ceiling is only roughly flat, so the rows just under it may graze rock, and Echovoids mounds below grow up to 10 blocks
    private static final int CEILING_CONTACT = 3;
    private static final int CLEARANCE = 11;
    private static final int INTRUSION_STRIDE = 2;
    private static final int MAX_INTRUSION_PERCENT = 5;

    private static final boolean TRACE = Boolean.getBoolean("isleweaver.traceCeiling");

    private static final ThreadLocal<Attempt> ATTEMPT = ThreadLocal.withInitial(Attempt::new);
    private static final AtomicInteger APPROVED = new AtomicInteger();
    private static final AtomicInteger UNCOVERED = new AtomicInteger();
    private static final AtomicInteger BURIED = new AtomicInteger();
    private static final AtomicInteger NO_BIOME = new AtomicInteger();
    private static final AtomicInteger NO_LAYER = new AtomicInteger();
    private static final AtomicBoolean WARNED = new AtomicBoolean();

    private static final class Attempt {
        Structure.GenerationContext context;
        int[] heights;
        boolean own;
    }

    private CeilingAnchorGate() {}

    public static void arm(Structure.GenerationContext context) {
        Attempt attempt = ATTEMPT.get();
        attempt.heights = null;
        attempt.context = BeyondTerrainState.isActive() && context.chunkGenerator() instanceof BeyondEndChunkGenerator
                ? context : null;
    }

    public static boolean handles(Structure.GenerationContext context) {
        return ATTEMPT.get().context == context;
    }

    public static Optional<Integer> firstHeight(Structure.GenerationContext context, BoundingBox box) {
        Attempt attempt = ATTEMPT.get();
        attempt.heights = layerHeights(context, box, attempt);
        return attempt.heights.length == 0 ? Optional.empty() : Optional.of(attempt.heights[0]);
    }

    public static Optional<Structure.GenerationStub> settle(Structure structure, Structure.GenerationContext context,
                                                            Optional<Structure.GenerationStub> found) {
        Attempt attempt = ATTEMPT.get();
        int[] heights = attempt.heights;
        boolean armed = attempt.context == context && heights != null;
        boolean own = attempt.own;
        attempt.context = null;
        attempt.heights = null;
        if (!armed) return found;
        if (found.isEmpty()) {
            if (TRACE) report(structure, context, heights.length == 0 ? NO_LAYER : null,
                    heights.length == 0 ? "no flat ceiling over the 5 anchor columns" : "Formations returned no stub");
            return found;
        }

        Structure.GenerationStub stub = found.get();
        int need = IsleweaverConfig.CEILING_MIN_ISLAND_COVER.get();
        LevelHeightAccessor level = context.heightAccessor();
        StructurePiecesBuilder builder = null;
        List<StructurePiece> pieces = null;
        long[] cells = null;
        boolean rigid = true;
        int chosen = -1;
        int oldRule = -1;
        int bestCover = -1;
        boolean buried = false;
        StringBuilder layers = TRACE ? new StringBuilder() : null;
        for (int i = 0; i < heights.length; i++) {
            int dy = heights[i] - heights[0];
            if (layers != null) layers.append(i == 0 ? "" : " ").append(heights[i]).append(':');
            if (!validBiome(context, stub.position().above(dy))) {
                if (layers != null) layers.append("biome");
                continue;
            }
            if (builder == null) {
                // nothing draws from the context random before Structure.generate builds the stub, so this is Formations' network
                builder = stub.getPiecesBuilder();
                pieces = builder.build().pieces();
                cells = footprintCells(pieces);
                rigid = allRigid(pieces);
            }
            if (dy != 0 && !rigid) {
                if (layers != null) layers.append("matched");
                continue;
            }
            int cover = coverPercent(cells, heights[i] - CEILING_CONTACT, heights[i] + COVER_UP, level);
            bestCover = Math.max(bestCover, cover);
            int[] rock = layers != null || cover >= need ? intrusion(pieces, heights[0], dy, layers == null) : null;
            if (layers != null) {
                int old = coverPercent(cells, heights[i] - COVER_DOWN, heights[i] + COVER_UP, level);
                if (oldRule < 0 && old >= need) oldRule = i;
                layers.append(cover).append("% old ").append(old).append("% rock ").append(rock[0]).append('/')
                        .append(rock[1]).append("% over ").append(rock[2]).append(' ').append(rock[5]).append("us clear ")
                        .append(rock[3]).append("% over ").append(rock[4]).append(' ').append(rock[6]).append("us");
            }
            if (chosen >= 0 || cover < need) continue;
            if (rock[2] > 0 || rock[4] > 0) {
                buried = true;
                continue;
            }
            chosen = i;
            if (layers == null) break;
        }
        if (chosen >= 0) {
            int dy = heights[chosen] - heights[0];
            if (dy != 0) builder.offsetPiecesVertically(dy);
            if (TRACE) report(structure, context, APPROVED, "approved layer " + (chosen + 1) + " old rule " + (oldRule + 1)
                    + " own=" + own + " [" + layers + "] cells=" + cells.length + " pieces=" + pieces.size()
                    + " boxes " + boxes(pieces));
            return Optional.of(new Structure.GenerationStub(stub.position().above(dy), Either.right(builder)));
        }
        if (TRACE) report(structure, context, buried ? BURIED : bestCover < 0 ? NO_BIOME : UNCOVERED, "refused, best cover "
                + bestCover + "% needs " + need + "% old rule " + (oldRule + 1) + " own=" + own + " [" + layers + "]");
        return Optional.empty();
    }

    private static void report(Structure structure, Structure.GenerationContext context, AtomicInteger counter, String outcome) {
        if (counter != null) counter.incrementAndGet();
        Isleweaver.LOGGER.info("[Isleweaver][Ceiling] {} chunk=[{},{}] {} (approved {}, uncovered {}, buried {}, no biome {}, "
                + "no layer {})",
                context.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure), context.chunkPos().x,
                context.chunkPos().z, outcome, APPROVED.get(), UNCOVERED.get(), BURIED.get(), NO_BIOME.get(), NO_LAYER.get());
    }

    private static String boxes(List<StructurePiece> pieces) {
        StringBuilder out = new StringBuilder();
        for (StructurePiece piece : pieces) {
            BoundingBox b = piece.getBoundingBox();
            out.append(out.isEmpty() ? "" : ";").append(b.minX()).append(',').append(b.minY()).append(',').append(b.minZ())
                    .append(',').append(b.maxX()).append(',').append(b.maxY()).append(',').append(b.maxZ());
        }
        return out.toString();
    }

    // Formations' own pick first (lowest block of every column), then each layer above the center column, bottom up
    private static int[] layerHeights(Structure.GenerationContext context, BoundingBox box, Attempt attempt) {
        LevelHeightAccessor level = context.heightAccessor();
        BlockPos center = box.getCenter();
        int[][] points = {{box.minX(), box.minZ()}, {box.minX(), box.maxZ()}, {box.maxX(), box.maxZ()},
                {box.maxX(), box.minZ()}, {center.getX(), center.getZ()}};
        int[][] undersides = new int[points.length][];
        for (int i = 0; i < points.length; i++) {
            int x = points[i][0], z = points[i][1];
            int highest = Math.min(context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                    level, context.randomState()), level.getMaxBuildHeight());
            NoiseColumn column = context.chunkGenerator().getBaseColumn(x, z, level, context.randomState());
            IntArrayList found = new IntArrayList();
            boolean airBelow = true;
            for (int y = level.getMinBuildHeight() + 1; y < highest; y++) {
                boolean air = column.getBlock(y).isAir();
                if (!air && airBelow) found.add(y);
                airBelow = air;
            }
            if (found.isEmpty()) {
                attempt.own = false;
                return new int[0];
            }
            undersides[i] = found.toIntArray();
        }
        IntArrayList heights = new IntArrayList();
        int[] lowest = new int[points.length];
        for (int i = 0; i < points.length; i++) lowest[i] = undersides[i][0];
        attempt.own = addIfFlat(heights, lowest);
        for (int y : undersides[points.length - 1]) {
            int[] layer = new int[points.length];
            for (int i = 0; i < points.length; i++) layer[i] = nearest(undersides[i], y);
            addIfFlat(heights, layer);
        }
        return heights.toIntArray();
    }

    private static boolean addIfFlat(IntArrayList heights, int[] layer) {
        double sum = 0;
        for (int y : layer) sum += y;
        int average = (int) Math.round(sum / layer.length);
        double deviation = 0;
        for (int y : layer) deviation += Math.abs(average - y);
        if (deviation / layer.length > MAX_MEAN_DEVIATION) return false;
        for (int i = 0; i < heights.size(); i++) {
            if (Math.abs(heights.getInt(i) - average) <= COVER_DOWN) return false;
        }
        heights.add(average);
        return true;
    }

    private static int nearest(int[] ys, int target) {
        int best = ys[0];
        for (int y : ys) if (Math.abs(y - target) < Math.abs(best - target)) best = y;
        return best;
    }

    private static boolean validBiome(Structure.GenerationContext context, BlockPos pos) {
        return context.validBiome().test(context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(pos.getX()),
                QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()), context.randomState().sampler()));
    }

    private static boolean allRigid(List<StructurePiece> pieces) {
        for (StructurePiece piece : pieces) {
            if (piece instanceof PoolElementStructurePiece element
                    && element.getElement().getProjection() != StructureTemplatePool.Projection.RIGID) return false;
        }
        return true;
    }

    // one column per 4x4 cell the pieces touch, so narrow bridges weigh as much as wide halls
    private static long[] footprintCells(List<StructurePiece> pieces) {
        Long2LongLinkedOpenHashMap cells = new Long2LongLinkedOpenHashMap();
        for (StructurePiece piece : pieces) {
            BoundingBox b = piece.getBoundingBox();
            for (int x = b.minX(); x <= b.maxX(); x++) {
                for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    cells.putIfAbsent(ChunkPos.asLong(Math.floorDiv(x, COVER_CELL), Math.floorDiv(z, COVER_CELL)),
                            ChunkPos.asLong(x, z));
                }
            }
        }
        return cells.values().toLongArray();
    }

    private static int coverPercent(long[] cells, int from, int to, LevelHeightAccessor level) {
        if (cells.length == 0) return 0;
        int lo = Math.max(level.getMinBuildHeight(), from);
        int hi = Math.min(level.getMaxBuildHeight() - 1, to);
        int covered = 0;
        for (long cell : cells) {
            if (BeyondTerrain.findSurfaceTop(ChunkPos.getX(cell), ChunkPos.getZ(cell), lo, hi) != Integer.MIN_VALUE) covered++;
        }
        return covered * 100 / cells.length;
    }

    private static int[] intrusion(List<StructurePiece> pieces, int ceiling, int dy, boolean stopAtFirst) {
        int worst = 0;
        int rock = 0;
        int samples = 0;
        int over = 0;
        int clearWorst = 0;
        int crowded = 0;
        long pieceNanos = 0;
        long clearNanos = 0;
        try {
            BeyondEndChunkGenerator.ColumnScratch scratch = BeyondEndChunkGenerator.getColumnScratch();
            for (StructurePiece piece : pieces) {
                BoundingBox b = piece.getBoundingBox();
                int top = Math.min(b.maxY(), ceiling - CEILING_CONTACT - 1);
                if (top < b.minY()) continue;
                int columns = ((b.maxX() - b.minX()) / INTRUSION_STRIDE + 1) * ((b.maxZ() - b.minZ()) / INTRUSION_STRIDE + 1);
                long t0 = System.nanoTime();
                int pieceRock = solidCells(b, b.minY(), top, dy, scratch);
                pieceNanos += System.nanoTime() - t0;
                int pieceSamples = columns * (top - b.minY() + 1);
                rock += pieceRock;
                samples += pieceSamples;
                worst = Math.max(worst, pieceRock * 100 / pieceSamples);
                if (pieceRock * 100 > MAX_INTRUSION_PERCENT * pieceSamples) {
                    over++;
                    if (stopAtFirst) break;
                    continue;
                }
                t0 = System.nanoTime();
                int clearRock = solidCells(b, b.minY() - CLEARANCE, b.minY() - 1, dy, scratch);
                clearNanos += System.nanoTime() - t0;
                clearWorst = Math.max(clearWorst, clearRock * 100 / (columns * CLEARANCE));
                if (clearRock * 100 > MAX_INTRUSION_PERCENT * columns * CLEARANCE) {
                    crowded++;
                    if (stopAtFirst) break;
                }
            }
        } catch (Throwable t) {
            if (WARNED.compareAndSet(false, true)) {
                Isleweaver.LOGGER.warn("[Isleweaver] The Beyond's terrain could not be read under a ceiling structure, "
                        + "it is skipped: {}", t.toString());
            }
            return new int[] {100, 100, 1, 100, 1, 0, 0};
        }
        return new int[] {worst, samples == 0 ? 0 : rock * 100 / samples, over, clearWorst, crowded,
                (int) (pieceNanos / 1000), (int) (clearNanos / 1000)};
    }

    private static int solidCells(BoundingBox b, int fromY, int toY, int dy, BeyondEndChunkGenerator.ColumnScratch scratch) {
        int solid = 0;
        for (int x = b.minX(); x <= b.maxX(); x += INTRUSION_STRIDE) {
            for (int z = b.minZ(); z <= b.maxZ(); z += INTRUSION_STRIDE) {
                BeyondEndChunkGenerator.initColumnScratch(x, z, (float) Math.sqrt((double) x * x + (double) z * z), scratch);
                for (int y = fromY; y <= toY; y++) {
                    if (BeyondEndChunkGenerator.isSolidTerrainScratch(y + dy, scratch)) solid++;
                }
            }
        }
        return solid;
    }
}
