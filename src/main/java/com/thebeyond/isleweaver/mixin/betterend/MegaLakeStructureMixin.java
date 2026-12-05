package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.api.compat.PancakeScan;
import com.thebeyond.isleweaver.Isleweaver;
import com.thebeyond.isleweaver.compat.betterend.BetterEndYGate;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

// seats the lake on its biome's layer, so column, height, biome and rim are read there instead of at the column's top and ceiling
@Pseudo
@Mixin(targets = {"org.betterx.betterend.world.structures.features.MegaLakeStructure",
        "org.betterx.betterend.world.structures.features.MegaLakeSmallStructure"}, remap = false)
public abstract class MegaLakeStructureMixin {
    private static final int ISLEWEAVER$MAX_RETRIES = 16;
    private static final ThreadLocal<Integer> isleweaver$centerSurface = new ThreadLocal<>();
    private static final ThreadLocal<int[]> isleweaver$seat = new ThreadLocal<>();
    private static volatile boolean isleweaver$seatLogged;

    private int[] isleweaver$spot(Structure.GenerationContext context) {
        if (!LakeLayer.isBeyond(context.chunkGenerator())) return null;
        int[] seat = isleweaver$seat.get();
        if (seat != null) return seat;
        ChunkPos chunk = context.chunkPos();
        return PancakeScan.pickEndBiomeSpotInChunk(context.chunkGenerator(), chunk.x, chunk.z,
                context.heightAccessor(), context.randomState(), ((Structure) (Object) this).biomes());
    }

    // a failed rim test retries the chunk's other layer seats, reseeded so every try draws the same radius and depth
    @WrapMethod(method = "generatePieces")
    private void isleweaver$retryOtherSeats(StructurePiecesBuilder builder, Structure.GenerationContext context,
            Operation<Void> original) {
        original.call(builder, context);
        if (!builder.isEmpty() || !LakeLayer.isBeyond(context.chunkGenerator())) return;
        int[] first = isleweaver$spot(context);
        ChunkPos chunk = context.chunkPos();
        List<int[]> seats = PancakeScan.orderedEndBiomeLayersInChunk(context.chunkGenerator(), chunk.x, chunk.z,
                context.heightAccessor(), context.randomState(), ((Structure) (Object) this).biomes(),
                PancakeScan.LAYER_MIN_HEADROOM);
        int tries = 0;
        for (int[] seat : seats) {
            if (tries >= ISLEWEAVER$MAX_RETRIES) break;
            if (first != null && seat[0] == first[0] && seat[2] == first[2] && Math.abs(seat[1] - first[1]) <= LakeLayer.SLACK) continue;
            tries++;
            context.random().setLargeFeatureSeed(context.seed(), chunk.x, chunk.z);
            isleweaver$seat.set(seat);
            try {
                original.call(builder, context);
            } finally {
                isleweaver$seat.remove();
            }
            if (!builder.isEmpty()) {
                if (LakeLayer.DEBUG) Isleweaver.LOGGER.info("[Isleweaver][megalake] retry seat chunk={} try={} seat={},{},{}",
                        chunk, tries, seat[0], seat[1], seat[2]);
                return;
            }
        }
        if (LakeLayer.DEBUG && tries > 0) Isleweaver.LOGGER.info("[Isleweaver][megalake] retry none chunk={} seats={} tries={}", chunk, seats.size(), tries);
    }

    @WrapOperation(method = "generatePieces", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ChunkPos;getBlockX(I)I"))
    private int isleweaver$spotX(ChunkPos chunk, int offset, Operation<Integer> op,
            @Local(argsOnly = true) Structure.GenerationContext context) {
        int x = op.call(chunk, offset);
        int[] spot = isleweaver$spot(context);
        return spot != null ? spot[0] : x;
    }

    @WrapOperation(method = "generatePieces", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ChunkPos;getBlockZ(I)I"))
    private int isleweaver$spotZ(ChunkPos chunk, int offset, Operation<Integer> op,
            @Local(argsOnly = true) Structure.GenerationContext context) {
        int z = op.call(chunk, offset);
        int[] spot = isleweaver$spot(context);
        return spot != null ? spot[2] : z;
    }

    @WrapOperation(method = "generatePieces", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getBaseHeight(IILnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)I"))
    private int isleweaver$centerOnLayer(ChunkGenerator gen, int x, int z, Heightmap.Types type, LevelHeightAccessor level,
            RandomState random, Operation<Integer> op, @Local(argsOnly = true) Structure.GenerationContext context) {
        if (!LakeLayer.isBeyond(gen)) return op.call(gen, x, z, type, level, random);
        int[] spot = isleweaver$spot(context);
        int surface = spot == null ? LakeLayer.NONE : LakeLayer.columnSurfaceNear(gen, x, z, spot[1], level, random);
        isleweaver$centerSurface.set(surface);
        if (surface == LakeLayer.NONE) return level.getMinBuildHeight();
        if (!isleweaver$seatLogged) {
            isleweaver$seatLogged = true;
            Isleweaver.LOGGER.info("[Isleweaver] Beyond owns minecraft:the_end, megalakes seat on their biome's layer and carve only that layer.");
        }
        return surface;
    }

    // the rim test reads the layer around the center, and a missing layer counts as a drop that rejects the lake
    @WrapOperation(method = "generatePieces", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getBaseHeight(IILnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)I"))
    private int isleweaver$rimOnLayer(ChunkGenerator gen, int x, int z, Heightmap.Types type, LevelHeightAccessor level,
            RandomState random, Operation<Integer> op) {
        Integer center = isleweaver$centerSurface.get();
        if (center == null || center == LakeLayer.NONE || !LakeLayer.isBeyond(gen)) return op.call(gen, x, z, type, level, random);
        int surface = LakeLayer.columnSurfaceNear(gen, x, z, center - 1, level, random);
        return surface == LakeLayer.NONE ? level.getMinBuildHeight() : surface;
    }

    @WrapOperation(method = "generatePieces", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelHeightAccessor;getMaxBuildHeight()I"))
    private int isleweaver$biomeAtLayer(LevelHeightAccessor level, Operation<Integer> op,
            @Local(argsOnly = true) Structure.GenerationContext context) {
        Integer center = isleweaver$centerSurface.get();
        if (center == null || center == LakeLayer.NONE || !LakeLayer.isBeyond(context.chunkGenerator())) return op.call(level);
        return center - 1;
    }

    @ModifyExpressionValue(method = "generatePieces", at = @At(value = "CONSTANT", args = "intValue=5", ordinal = 0))
    private int isleweaver$relativizeYFloor(int original, @Local(argsOnly = true) Structure.GenerationContext context) {
        return LakeLayer.isBeyond(context.chunkGenerator()) ? BetterEndYGate.dimRelative(original) : original;
    }
}
