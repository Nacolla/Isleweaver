package com.thebeyond.isleweaver.mixin.quark;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.thebeyond.isleweaver.compat.quark.IslandSeat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Random;

@Pseudo
@Mixin(targets = "org.violetmoon.quark.content.world.gen.BigStoneClusterGenerator", remap = false)
public abstract class BigStoneClusterGeneratorMixin {
    @Shadow protected abstract boolean canPlaceBlock(ServerLevelAccessor world, BlockPos pos);

    @ModifyReturnValue(method = "getSourcesInChunk", at = @At("RETURN"))
    private BlockPos[] isleweaver$settleOnIsland(BlockPos[] sources, WorldGenRegion level, Random random,
                                                 ChunkGenerator generator, BlockPos chunkCorner) {
        boolean fillsAir = sources.length > 0 && canPlaceBlock(level, sources[0].atY(level.getMaxBuildHeight() - 1));
        return fillsAir ? IslandSeat.settle(level, sources) : sources;
    }
}
