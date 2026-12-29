package com.thebeyond.isleweaver.compat.quark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;
import java.util.Random;

public final class SpireSeat {
    private static final int FOOT = 6;
    private static final int ROOT = 5;
    private static final int TALLEST = 69;
    private static final int SHORTEST = 50;
    private static final int SPIRAL = 22;
    private static final int TRIES = 48;

    private SpireSeat() {}

    public static BlockPos find(WorldGenRegion level, BlockPos drawn, Random random) {
        Holder<Biome> biome = level.getBiomeManager().getBiome(drawn);
        List<BoundingBox> built = IslandSeat.built(level, drawn);
        BlockPos spot = drawn;
        for (int i = 0; i < TRIES; i++) {
            if (spot != null && stands(level, spot) && level.getBiomeManager().getBiome(spot).equals(biome)
                    && built.stream().noneMatch(IslandSeat.around(spot, FOOT, TALLEST)::intersects)) return spot;
            spot = ground(level, (drawn.getX() & ~15) + random.nextInt(16), (drawn.getZ() & ~15) + random.nextInt(16));
        }
        return null;
    }

    public static int highest(WorldGenLevel level) {
        return level.getMaxBuildHeight() - 1 - SPIRAL - SHORTEST;
    }

    public static BlockPos ground(WorldGenLevel level, int x, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, highest(level), z);
        while (!level.getBlockState(pos).is(Blocks.END_STONE)) {
            if (pos.getY() <= level.getMinBuildHeight()) return null;
            pos.move(0, -1, 0);
        }
        return pos.immutable();
    }

    private static boolean stands(WorldGenLevel level, BlockPos at) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = 1; y <= TALLEST; y++) {
            if (!level.getBlockState(pos.setWithOffset(at, 0, y, 0)).isAir()) return false;
        }
        for (int y = 1; y <= ROOT; y++) {
            if (!level.getBlockState(pos.setWithOffset(at, 0, -y, 0)).is(Blocks.END_STONE)) return false;
        }
        for (int dx = -FOOT; dx <= FOOT; dx++) {
            for (int dz = -FOOT; dz <= FOOT; dz++) {
                if (dx * dx + dz * dz <= 49 && !(held(level, at, pos, dx, dz) && clear(level, at, pos, dx, dz))) return false;
            }
        }
        // room for the shaft, then for the spiral that turns 50 to 90 blocks up
        return open(at, 3, 9, TALLEST) && open(at, 8, 50, 90) && open(at, 14, 50, 90);
    }

    private static boolean open(BlockPos spot, int reach, int from, int to) {
        for (double turn = 0; turn < 6; turn += Math.PI / 4) {
            int dx = (int) Math.round(reach * Math.cos(turn)), dz = (int) Math.round(reach * Math.sin(turn));
            if (!IslandSeat.open(spot.offset(dx, 0, dz), from, to)) return false;
        }
        return true;
    }

    private static boolean held(WorldGenLevel level, BlockPos at, BlockPos.MutableBlockPos pos, int dx, int dz) {
        for (int y = 0; y <= ROOT + 1; y++) if (level.getBlockState(pos.setWithOffset(at, dx, -y, dz)).canOcclude()) return true;
        return false;
    }

    private static boolean clear(WorldGenLevel level, BlockPos at, BlockPos.MutableBlockPos pos, int dx, int dz) {
        for (int y = 1; y <= 3; y++) {
            BlockState state = level.getBlockState(pos.setWithOffset(at, dx, y, dz));
            if (state.canOcclude() && !state.is(Blocks.END_STONE)) return false;
        }
        return true;
    }
}
