package com.thebeyond.isleweaver.compat.phantasm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Predicate;

public final class Underside {
    public static final TagKey<Block> GROWABLE = TagKey.create(
            Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("phantasm", "end_plants_growable_on"));
    private static final int SLOPE = 8;

    private Underside() {}

    public static int below(WorldGenLevel level, BlockPos origin, Predicate<BlockState> ceiling) {
        int none = level.getMaxBuildHeight();
        BlockPos.MutableBlockPos pos = origin.mutable();
        int y = origin.getY();
        while (level.getBlockState(pos.setY(y)).isAir()) {
            if (--y < origin.getY() - SLOPE) return none;
        }
        while (!level.getBlockState(pos.setY(y)).isAir()) {
            if (--y < level.getMinBuildHeight()) return none;
        }
        return ceiling.test(level.getBlockState(pos.setY(y + 1))) ? y : none;
    }
}
