package com.thebeyond.isleweaver.compat.quark;

import com.thebeyond.api.worldgen.BeyondTerrain;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

// the middle of a stone cluster on a Beyond island, which Quark takes for the plain position it asked for
public final class IslandSeat extends BlockPos {
    private static final int VOID = Integer.MIN_VALUE;
    private static final int SLOPE = 12;
    private static final int STEP = 4;
    private static final int ROOM = 4;
    private static final int GRID = 16 / STEP + 2 * ROOM;
    private static final int REACH = 26;
    private static final int CORE = 10;
    private static final int TALLEST = 50;
    private static final double HELD = 0.9;
    private static final double SMALLEST = 0.35;

    private final int depth;
    private final List<BoundingBox> built;
    private double scale = 1;
    private final Integer[] tops = new Integer[(2 * REACH + 1) * (2 * REACH + 1)];

    private IslandSeat(BlockPos ground, int depth, List<BoundingBox> built) {
        super(ground);
        this.depth = depth;
        this.built = built;
    }

    // every chunk around a cluster works the seat out alone, so it reads the terrain formula and never the blocks
    public static BlockPos[] settle(WorldGenRegion level, BlockPos[] sources) {
        if (sources.length == 0 || !LakeLayer.isBeyond(level)) return sources;
        BlockPos drawn = sources[0];
        int floor = level.getMinBuildHeight(), ceiling = level.getMaxBuildHeight() - 1;
        int ground = BeyondTerrain.findSurfaceTop(drawn.getX(), drawn.getZ(), floor, ceiling);
        if (ground == VOID) return new BlockPos[0];
        Holder<Biome> biome = biome(level, drawn.atY(ground));
        BlockPos corner = new BlockPos((drawn.getX() & ~15) + 2 - ROOM * STEP, 0, (drawn.getZ() & ~15) + 2 - ROOM * STEP);
        int[][] tops = new int[GRID][GRID];
        for (int i = 0; i < GRID; i++) {
            for (int j = 0; j < GRID; j++) {
                tops[i][j] = BeyondTerrain.findSurfaceTop(corner.getX() + i * STEP, corner.getZ() + j * STEP, floor, ceiling);
            }
        }
        List<BoundingBox> built = built(level, drawn);
        BlockPos seat = null;
        int widest = 0;
        for (int i = ROOM; i < GRID - ROOM; i++) {
            for (int j = ROOM; j < GRID - ROOM; j++) {
                int room = room(tops, i, j);
                if (room <= widest) continue;
                BlockPos spot = corner.offset(i * STEP, tops[i][j], j * STEP);
                if (!biome(level, spot).equals(biome) || built.stream().anyMatch(around(spot, CORE, TALLEST)::intersects)) continue;
                widest = room;
                seat = spot;
            }
        }
        if (seat == null) return new BlockPos[0];
        int depth = 1;
        while (depth < 2 * SLOPE && BeyondTerrain.isSolidAt(seat.getX(), seat.getY() - depth, seat.getZ())) depth++;
        BoundingBox window = around(seat, REACH, TALLEST);
        List<BoundingBox> near = built.stream().filter(window::intersects).map(box -> cut(box, window)).toList();
        return new BlockPos[]{new IslandSeat(seat, depth, near)};
    }

    private static Holder<Biome> biome(WorldGenRegion level, BlockPos at) {
        return level.getUncachedNoiseBiome(
                QuartPos.fromBlock(at.getX()), QuartPos.fromBlock(at.getY()), QuartPos.fromBlock(at.getZ()));
    }

    // Quark's clusters fill rooms and its spires cut through walls, so neither gets a spot inside a structure
    static List<BoundingBox> built(WorldGenRegion level, BlockPos drawn) {
        return ChunkPos.rangeClosed(new ChunkPos(drawn), 6).filter(at -> level.hasChunk(at.x, at.z))
                .flatMap(at -> level.getChunk(at.x, at.z, ChunkStatus.STRUCTURE_STARTS).getAllStarts().values().stream())
                .filter(StructureStart::isValid).flatMap(start -> start.getPieces().stream())
                .map(StructurePiece::getBoundingBox).toList();
    }

    static BoundingBox around(BlockPos ground, int reach, int height) {
        return BoundingBox.fromCorners(ground.offset(-reach, -SLOPE, -reach), ground.offset(reach, height, reach));
    }

    private static BoundingBox cut(BoundingBox box, BoundingBox window) {
        return new BoundingBox(
                Math.max(box.minX(), window.minX()), Math.max(box.minY(), window.minY()), Math.max(box.minZ(), window.minZ()),
                Math.min(box.maxX(), window.maxX()), Math.min(box.maxY(), window.maxY()), Math.min(box.maxZ(), window.maxZ()));
    }

    private static int room(int[][] tops, int i, int j) {
        if (tops[i][j] == VOID) return 0;
        int held = 0;
        for (int di = -ROOM; di <= ROOM; di++) {
            for (int dj = -ROOM; dj <= ROOM; dj++) {
                int top = tops[i + di][j + dj];
                if (di * di + dj * dj <= ROOM * ROOM + 1 && top != VOID && Math.abs(top - tops[i][j]) <= SLOPE) held++;
            }
        }
        return held;
    }

    public boolean fits(Predicate<BlockPos> shape, Vec3 radius) {
        double full = Math.min(1, Math.min(REACH / Math.max(radius.x, radius.z), TALLEST / radius.y));
        for (scale = full; scale >= full * SMALLEST; ) {
            int height = (int) (radius.y * scale);
            List<BlockPos> outline = outline(shape, height);
            double held = outline.stream().filter(at -> top(at) != VOID).count() / (double) outline.size();
            if (held >= HELD && outline.stream().allMatch(at -> open(at, SLOPE + 1, height))
                    && built.stream().flatMap(BlockPos::betweenClosedStream).noneMatch(shape)) return true;
            // the foot grows with the square of the size, so the root skips the sizes that would still lack ground
            scale *= Math.min(0.9, Math.sqrt(held / HELD));
        }
        return false;
    }

    private List<BlockPos> outline(Predicate<BlockPos> shape, int height) {
        List<BlockPos> outline = new ArrayList<>();
        for (int dx = -REACH; dx <= REACH; dx += 2) {
            for (int dz = -REACH; dz <= REACH; dz += 2) {
                BlockPos.MutableBlockPos at = mutable().move(dx, 0, dz);
                while (at.getY() < getY() + height && !shape.test(at)) at.move(0, 5, 0);
                if (at.getY() < getY() + height) outline.add(at.atY(getY()));
            }
        }
        return outline;
    }

    static boolean open(BlockPos at, int from, int to) {
        return BeyondTerrain.findSurfaceTop(at.getX(), at.getZ(), at.getY() + from, at.getY() + to) == VOID;
    }

    // the cluster only fills air above the ground, and past the edge it hangs at most half as deep as the rock under its middle
    public BlockPos inShape(BlockPos pos, double height) {
        int top = top(pos);
        if (pos.getY() <= top) return pos.atY(VOID);
        double down = top == VOID && pos.getY() < getY() ? Math.max(1, 2 * height * scale / depth) : 1;
        return new BlockPos(stretch(getX(), pos.getX(), 1), stretch(getY(), pos.getY(), down), stretch(getZ(), pos.getZ(), 1));
    }

    private int stretch(int middle, int at, double by) {
        return middle + (int) Math.round((at - middle) * by / scale);
    }

    private int top(BlockPos at) {
        int dx = at.getX() - getX() + REACH, dz = at.getZ() - getZ() + REACH;
        if (dx < 0 || dz < 0 || dx > 2 * REACH || dz > 2 * REACH) return VOID;
        int column = dx * (2 * REACH + 1) + dz;
        if (tops[column] == null) tops[column] = BeyondTerrain.findSurfaceTop(at.getX(), at.getZ(), getY() - SLOPE, getY() + SLOPE);
        return tops[column];
    }
}
