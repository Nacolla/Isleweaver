package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thebeyond.isleweaver.Isleweaver;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

// pancake lakes add to Better End's lakes without carving into them: a carve that reaches a lake's pieces is skipped
@Pseudo
@Mixin(targets = "com.thebeyond.common.worldgen.features.compat.PancakeLakeFeature", remap = false)
public abstract class PancakeLakeFeatureMixin {
    @Unique
    private static final List<ResourceLocation> isleweaver$LAKES = List.of(
            ResourceLocation.fromNamespaceAndPath("betterend", "megalake"),
            ResourceLocation.fromNamespaceAndPath("betterend", "megalake_small"),
            ResourceLocation.fromNamespaceAndPath("betterend", "end_lake"),
            ResourceLocation.fromNamespaceAndPath("betterend", "end_lake_normal"),
            ResourceLocation.fromNamespaceAndPath("betterend", "end_lake_rare"));

    @WrapOperation(method = "the_beyond$place", at = @At(value = "INVOKE",
            target = "Lcom/thebeyond/common/worldgen/features/compat/PancakeLakeFeature;carveLake(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/util/RandomSource;IIIFFI)V"))
    private void isleweaver$keepOffLakes(WorldGenLevel level, RandomSource random, int cx, int cy, int cz, float radius,
            float depth, int minBottomY, Operation<Void> op) {
        if (LakeLayer.isBeyond(level) && isleweaver$reachesLake(level, cx, cy, cz, radius, depth, minBottomY)) {
            if (LakeLayer.DEBUG) Isleweaver.LOGGER.info("[Isleweaver][pancake] skip {} {} {}", cx, cy, cz);
            return;
        }
        op.call(level, random, cx, cy, cz, radius, depth, minBottomY);
    }

    // the box holds every block carveLake writes, and starts up to 8 chunks away are readable in the features step
    @Unique
    private static boolean isleweaver$reachesLake(WorldGenLevel level, int cx, int cy, int cz, float radius, float depth,
            int minBottomY) {
        int r = Mth.ceil(radius * 1.2F) + 1;
        BoundingBox box = new BoundingBox(cx - r, Math.max(minBottomY, cy - Mth.ceil(depth) - 3), cz - r,
                cx + r, cy + 13, cz + r);
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<Structure> lakes = new ArrayList<>(isleweaver$LAKES.size());
        for (ResourceLocation id : isleweaver$LAKES) {
            Structure lake = registry.get(id);
            if (lake != null) lakes.add(lake);
        }
        int chunkX = cx >> 4, chunkZ = cz >> 4;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                ChunkAccess chunk = level.getChunk(chunkX + dx, chunkZ + dz, ChunkStatus.STRUCTURE_STARTS, false);
                if (chunk == null) continue;
                for (Structure lake : lakes) {
                    StructureStart start = chunk.getStartForStructure(lake);
                    if (start == null || !start.isValid() || !start.getBoundingBox().intersects(box)) continue;
                    for (StructurePiece piece : start.getPieces()) {
                        if (piece.getBoundingBox().intersects(box)) return true;
                    }
                }
            }
        }
        return false;
    }
}
