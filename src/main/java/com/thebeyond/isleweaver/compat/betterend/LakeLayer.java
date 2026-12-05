package com.thebeyond.isleweaver.compat.betterend;

import com.thebeyond.api.worldgen.BeyondEndBiomeSourceApi;
import com.thebeyond.api.worldgen.BeyondTerrainState;
import com.thebeyond.isleweaver.Isleweaver;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.function.IntPredicate;

// keeps Better End's megalake on the layer its start sits on: heights are read near that layer and writes stay inside it
public final class LakeLayer {
    // LakePiece itself counts a column as lake ground when its surface is within 8 blocks of the center
    public static final int SLACK = 8;
    public static final int NONE = Integer.MIN_VALUE;
    private static final int FLOOR = 2;
    private static final int REACH = 64;
    public static final boolean DEBUG = Boolean.getBoolean("isleweaver.debug.megalake");
    private static final ThreadLocal<Band> BAND = new ThreadLocal<>();

    private LakeLayer() {}

    public static boolean isBeyond(ChunkGenerator gen) {
        return BeyondTerrainState.isActive() && gen.getBiomeSource() instanceof BeyondEndBiomeSourceApi;
    }

    public static boolean isBeyond(WorldGenLevel level) {
        return BeyondTerrainState.isActive() && isBeyond(level.getLevel().getChunkSource().getGenerator());
    }

    // first air above the highest ground within SLACK of y0, just above the window if it is all ground, NONE if it is all air
    public static int surfaceNear(IntPredicate ground, int y0) {
        boolean above = ground.test(y0 + SLACK + 1);
        boolean allGround = above;
        for (int y = y0 + SLACK; y >= y0 - SLACK; y--) {
            boolean here = ground.test(y);
            if (here && !above) return y + 1;
            allGround &= here;
            above = here;
        }
        return allGround ? y0 + SLACK + 1 : NONE;
    }

    public static int columnSurfaceNear(ChunkGenerator gen, int x, int z, int y0, LevelHeightAccessor level, RandomState rs) {
        NoiseColumn column = gen.getBaseColumn(x, z, level, rs);
        int min = level.getMinBuildHeight(), max = level.getMaxBuildHeight();
        return surfaceNear(y -> y >= min && y < max && !column.getBlock(y).isAir(), y0);
    }

    public static int worldSurfaceNear(BlockGetter level, int x, int z, int y0) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y0, z);
        return surfaceNear(y -> isGround(level.getBlockState(pos.setY(y))), y0);
    }

    // water counts as ground, so a column the lake already filled in a neighbouring chunk still reads as lake ground
    private static boolean isGround(BlockState state) {
        return state.blocksMotion() || !state.getFluidState().isEmpty();
    }

    public static Band open(int centerY, int chunkX, int chunkZ, LevelHeightAccessor level) {
        Band band = new Band(centerY - 1, chunkX << 4, chunkZ << 4, level.getMinBuildHeight(), level.getMaxBuildHeight(), BAND.get());
        BAND.set(band);
        return band;
    }

    public static void close(Band band) {
        if (band.previous == null) BAND.remove();
        else BAND.set(band.previous);
        if (DEBUG) {
            Isleweaver.LOGGER.info("[Isleweaver] megalake chunk {} {} top y={} writes kept={} clamped={} walls in open columns={}",
                    band.x0 >> 4, band.z0 >> 4, band.y0, band.kept, band.clamped, band.walls);
        }
    }

    public static boolean allowWrite(ChunkAccess chunk, BlockPos pos, BlockState state) {
        Band band = BAND.get();
        return band == null || band.allow(chunk, pos, state);
    }

    // bounds for each column of one lake in one chunk, measured on the column's first write while it is still untouched
    public static final class Band {
        private final int y0, x0, z0, min, max;
        private final Band previous;
        private final int[] lo = new int[256], hi = new int[256], solidLo = new int[256], solidHi = new int[256];
        private final boolean[] measured = new boolean[256];
        private int kept, clamped, walls;

        private Band(int y0, int x0, int z0, int min, int max, Band previous) {
            this.y0 = y0;
            this.x0 = x0;
            this.z0 = z0;
            this.min = min;
            this.max = max;
            this.previous = previous;
        }

        private boolean allow(ChunkAccess chunk, BlockPos pos, BlockState state) {
            if (chunk.getPos().x != x0 >> 4 || chunk.getPos().z != z0 >> 4) return true;
            // LakePiece writes with chunk-local x and z, so the column comes from the low bits
            int i = (pos.getX() & 15) << 4 | (pos.getZ() & 15);
            if (!measured[i]) {
                measure(chunk, pos.getX(), pos.getZ(), i);
                measured[i] = true;
            }
            int y = pos.getY();
            boolean ok = state.blocksMotion() ? y >= solidLo[i] && y <= solidHi[i] : y >= lo[i] && y <= hi[i];
            if (!ok) clamped++;
            else if (lo[i] > hi[i]) walls++;
            else kept++;
            return ok;
        }

        // ground near the lake keeps water and carving inside its own run, an open column only takes the walls holding the water
        private void measure(ChunkAccess chunk, int x, int z, int i) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y0, z);
            IntPredicate ground = y -> y >= min && y < max && isGround(chunk.getBlockState(pos.setY(y)));
            int surface = surfaceNear(ground, y0);
            if (surface != NONE) {
                int top = surface - 1;
                if (ground.test(surface)) {
                    int y = surface;
                    while (y < max && y <= y0 + REACH && ground.test(y)) y++;
                    top = y - 1;
                }
                int bottom = top;
                while (bottom - 1 >= min && ground.test(bottom - 1)) bottom--;
                int ceiling = top + 1;
                while (ceiling < max && ceiling <= top + REACH && !ground.test(ceiling)) ceiling++;
                int roof = ceiling < max && ceiling <= top + REACH ? ceiling - 1 : Integer.MAX_VALUE;
                lo[i] = bottom + FLOOR;
                hi[i] = roof;
                solidLo[i] = bottom;
                solidHi[i] = roof;
            } else {
                int below = y0 - SLACK - 1;
                while (below >= min && below >= y0 - REACH && !ground.test(below)) below--;
                int above = y0 + SLACK + 1;
                while (above < max && above <= y0 + REACH && !ground.test(above)) above++;
                lo[i] = Integer.MAX_VALUE;
                hi[i] = Integer.MIN_VALUE;
                solidLo[i] = below + 1;
                solidHi[i] = above - 1;
            }
        }
    }
}
