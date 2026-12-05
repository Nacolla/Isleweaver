package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// the piece reads biome and surface at y=0 and the column's top, on layered terrain both belong to other layers
@Pseudo
@Mixin(targets = "org.betterx.betterend.world.structures.piece.LakePiece", remap = false)
public abstract class LakePieceMixin {
    @Shadow
    private BlockPos center;

    @WrapMethod(method = "postProcess")
    private void isleweaver$carveOnlyOwnLayer(WorldGenLevel level, StructureManager manager, ChunkGenerator gen, RandomSource random,
            BoundingBox box, ChunkPos chunkPos, BlockPos pivot, Operation<Void> original) {
        if (!LakeLayer.isBeyond(gen)) {
            original.call(level, manager, gen, random, box, chunkPos, pivot);
            return;
        }
        LakeLayer.Band band = LakeLayer.open(center.getY(), chunkPos.x, chunkPos.z, level);
        try {
            original.call(level, manager, gen, random, box, chunkPos, pivot);
        } finally {
            LakeLayer.close(band);
        }
    }

    @WrapOperation(method = "getHeight", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/WorldGenLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"))
    private Holder<Biome> isleweaver$biomeOnLayer(WorldGenLevel level, BlockPos pos, Operation<Holder<Biome>> op) {
        if (!LakeLayer.isBeyond(level)) return op.call(level, pos);
        int surface = LakeLayer.worldSurfaceNear(level, pos.getX(), pos.getZ(), center.getY() - 1);
        int y = surface == LakeLayer.NONE ? center.getY() - 1 : surface - 1;
        return op.call(level, new BlockPos(pos.getX(), y, pos.getZ()));
    }

    @WrapOperation(method = "getHeight", at = @At(value = "INVOKE",
            target = "worldgenSurfaceHeight(Lnet/minecraft/world/level/WorldGenLevel;II)I"))
    private int isleweaver$surfaceOnLayer(WorldGenLevel level, int x, int z, Operation<Integer> op) {
        if (!LakeLayer.isBeyond(level)) return op.call(level, x, z);
        int surface = LakeLayer.worldSurfaceNear(level, x, z, center.getY() - 1);
        // no ground near the lake: far enough that the piece rejects the column
        return surface == LakeLayer.NONE ? center.getY() + 4 * LakeLayer.SLACK : surface;
    }
}
