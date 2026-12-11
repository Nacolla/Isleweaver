package com.thebeyond.isleweaver.mixin.betterend;

import com.thebeyond.common.worldgen.BeyondEndChunkGenerator;
import com.thebeyond.isleweaver.compat.betterend.TunnelPlan;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BeyondEndChunkGenerator.class)
public abstract class CarverStageMixin {
    // the last stage before a neighbour may decorate into this chunk
    @Inject(method = "applyCarvers", at = @At("TAIL"))
    private void isleweaver$drawTunnel(WorldGenRegion level, long seed, RandomState random, BiomeManager biomes, StructureManager structures,
            ChunkAccess chunk, GenerationStep.Carving step, CallbackInfo ci) {
        TunnelPlan.draw(level, chunk);
    }
}
