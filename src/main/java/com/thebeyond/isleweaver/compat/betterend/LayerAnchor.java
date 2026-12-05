package com.thebeyond.isleweaver.compat.betterend;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;

public final class LayerAnchor {
    private static final int REACH = 32;
    private static final ThreadLocal<Integer> ANCHOR = new ThreadLocal<>();

    private LayerAnchor() {}

    public static Integer enter(int y) {
        Integer previous = ANCHOR.get();
        ANCHOR.set(y);
        return previous;
    }

    public static void exit(Integer previous) {
        if (previous == null) ANCHOR.remove();
        else ANCHOR.set(previous);
    }

    public static boolean active() {
        return ANCHOR.get() != null;
    }

    public static int surfaceY(BlockGetter level, int x, int z, int floor) {
        int y0 = ANCHOR.get();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y0, z);
        if (!level.getBlockState(pos).isAir()) {
            for (int y = y0 + 1; y <= y0 + REACH; y++) {
                if (level.getBlockState(pos.setY(y)).isAir()) return y;
            }
            return floor;
        }
        for (int y = y0 - 1; y >= y0 - REACH && y >= floor; y--) {
            if (!level.getBlockState(pos.setY(y)).isAir()) return y + 1;
        }
        return floor;
    }
}
