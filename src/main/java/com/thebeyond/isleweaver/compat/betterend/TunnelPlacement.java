package com.thebeyond.isleweaver.compat.betterend;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

import java.util.stream.Stream;

// stands in for the tunnel's biome filter, which reads one spot of a chunk that round caves and neighbours may have changed
public final class TunnelPlacement extends PlacementModifier {
    public static final TunnelPlacement INSTANCE = new TunnelPlacement();
    private static final PlacementModifier SURFACES = HeightmapPlacement.onHeightmap(Heightmap.Types.MOTION_BLOCKING);

    private TunnelPlacement() {}

    @Override
    public Stream<BlockPos> getPositions(PlacementContext context, RandomSource random, BlockPos pos) {
        // the Beyond counts a column's surfaces once per chunk for every feature, so this asks before the tunnel opens one more
        Stream<BlockPos> surfaces = SURFACES.getPositions(context, random, pos);
        if (!LakeLayer.isBeyond(context.generator())) return surfaces.flatMap(at -> BiomeFilter.biome().getPositions(context, random, at));
        return TunnelPlan.runs(context.getLevel().getLevel(), pos.getX() >> 4, pos.getZ() >> 4) ? Stream.of(pos) : Stream.empty();
    }

    @Override
    public PlacementModifierType<?> type() {
        return PlacementModifierType.BIOME_FILTER;
    }
}
