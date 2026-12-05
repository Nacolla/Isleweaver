package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.api.compat.PancakeScan;
import com.thebeyond.api.worldgen.BeyondEndBiomeSourceApi;
import com.thebeyond.isleweaver.Isleweaver;
import com.thebeyond.isleweaver.compat.betterend.BetterEndYGate;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;

// lake and sulphuric cave starts sit on their biome's layer, and their y=10 gates count from the dimension floor
@Pseudo
@Mixin(targets = {"org.betterx.betterend.world.structures.features.EndLakeStructure",
        "org.betterx.betterend.world.structures.features.EndSulphuricCaveStructure"}, remap = false)
public abstract class EndLakeStructureMixin {
    @ModifyExpressionValue(method = "generatePieces", at = @At(value = "CONSTANT", args = "intValue=10"))
    private int isleweaver$relativizeYFloor(int original, @Local(argsOnly = true) Structure.GenerationContext context) {
        if (!(context.chunkGenerator().getBiomeSource() instanceof BeyondEndBiomeSourceApi)) return original;
        return BetterEndYGate.dimRelative(original);
    }

    // the basin is dug from the water level, so no dry band forms between the shore and the water
    @ModifyArg(method = "generatePieces", index = 0, at = @At(value = "INVOKE",
            target = "Lorg/betterx/betterend/world/structures/piece/EndLakePiece;<init>(Lnet/minecraft/core/BlockPos;IFFLnet/minecraft/util/RandomSource;Lnet/minecraft/core/Holder;)V"))
    private BlockPos isleweaver$basinFromWaterLevel(BlockPos center, int waterLevel, float radius, float depth,
            RandomSource random, Holder<Biome> biome, @Local(argsOnly = true) Structure.GenerationContext context) {
        if (!(context.chunkGenerator().getBiomeSource() instanceof BeyondEndBiomeSourceApi)) return center;
        return new BlockPos(center.getX(), waterLevel, center.getZ());
    }

    @Unique
    private static final ThreadLocal<Integer> isleweaver$centerSurface = new ThreadLocal<>();
    @Unique
    private static final ThreadLocal<int[]> isleweaver$seat = new ThreadLocal<>();
    @Unique
    private static final int[] ISLEWEAVER$NATIVE = new int[0];
    @Unique
    private static final int ISLEWEAVER$MAX_RETRIES = 8;

    @Unique
    private int[] isleweaver$spot(Structure.GenerationContext context) {
        if (!LakeLayer.isBeyond(context.chunkGenerator())) return null;
        int[] seat = isleweaver$seat.get();
        if (seat != null) return seat == ISLEWEAVER$NATIVE ? null : seat;
        ChunkPos chunk = context.chunkPos();
        return PancakeScan.pickEndBiomeSpotInChunk(context.chunkGenerator(), chunk.x, chunk.z,
                context.heightAccessor(), context.randomState(), ((Structure) (Object) this).biomes());
    }

    // lakes that fail the rim test and caves too big for their island retry the chunk's other seats, drawn at the same size
    @WrapMethod(method = "generatePieces")
    private void isleweaver$retryOtherSeats(StructurePiecesBuilder builder, Structure.GenerationContext context,
            Operation<Void> original) {
        boolean cave = getClass().getName().endsWith(".EndSulphuricCaveStructure");
        isleweaver$caveFit.remove();
        original.call(builder, context);
        if (cave ? isleweaver$caveFits(builder) : !builder.isEmpty()) return;
        int[] first = isleweaver$spot(context);
        if (first == null) return;
        ChunkPos chunk = context.chunkPos();
        List<int[]> seats = PancakeScan.orderedEndBiomeLayersInChunk(context.chunkGenerator(), chunk.x, chunk.z,
                context.heightAccessor(), context.randomState(), ((Structure) (Object) this).biomes(),
                PancakeScan.LAYER_MIN_HEADROOM);
        int tries = 0;
        int[] seat0 = first, best = null;
        for (int[] seat : seats) {
            if (tries >= ISLEWEAVER$MAX_RETRIES) break;
            if (seat[0] == first[0] && seat[2] == first[2] && Math.abs(seat[1] - first[1]) <= LakeLayer.SLACK) continue;
            tries++;
            if (cave) {
                int[] fit = isleweaver$caveFit.get();
                if (fit != null && (best == null || fit[0] > best[3])) best = new int[] {seat0[0], seat0[1], seat0[2], fit[0]};
                builder.clear();
                isleweaver$caveFit.remove();
                seat0 = seat;
                isleweaver$tryAt(seat, builder, context, original);
                if (isleweaver$caveFits(builder)) return;
                continue;
            }
            if (isleweaver$tryAt(seat, builder, context, original)) {
                if (LakeLayer.DEBUG) Isleweaver.LOGGER.info("[Isleweaver][lake] retry seat chunk={} try={} seat={},{},{}",
                        chunk, tries, seat[0], seat[1], seat[2]);
                return;
            }
        }
        if (cave) {
            int[] fit = isleweaver$caveFit.get();
            if (fit != null && best != null && best[3] > fit[0]) {
                builder.clear();
                isleweaver$tryAt(new int[] {best[0], best[1], best[2]}, builder, context, original);
            }
            if (LakeLayer.DEBUG) Isleweaver.LOGGER.info("[Isleweaver][cave] thickest seat chunk={} tries={}", chunk, tries);
            return;
        }
        boolean kept = isleweaver$tryAt(ISLEWEAVER$NATIVE, builder, context, original);
        if (LakeLayer.DEBUG) Isleweaver.LOGGER.info("[Isleweaver][lake] {} chunk={} tries={}", kept ? "native" : "none", chunk, tries);
    }

    @Unique
    private static boolean isleweaver$tryAt(int[] seat, StructurePiecesBuilder builder, Structure.GenerationContext context,
            Operation<Void> original) {
        context.random().setLargeFeatureSeed(context.seed(), context.chunkPos().x, context.chunkPos().z);
        isleweaver$seat.set(seat);
        try {
            original.call(builder, context);
        } finally {
            isleweaver$seat.remove();
        }
        return !builder.isEmpty();
    }

    // the piece goes to the spot already picked for it, since the top of a random column may belong to another biome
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

    @WrapOperation(method = "generatePieces", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getBaseHeight(IILnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)I"))
    private int isleweaver$centerOnLayer(ChunkGenerator gen, int x, int z, Heightmap.Types type, LevelHeightAccessor level,
            RandomState random, Operation<Integer> op, @Local(argsOnly = true) Structure.GenerationContext context) {
        int[] spot = isleweaver$spot(context);
        if (spot == null) {
            isleweaver$centerSurface.remove();
            return op.call(gen, x, z, type, level, random);
        }
        int surface = LakeLayer.columnSurfaceNear(gen, x, z, spot[1], level, random);
        isleweaver$centerSurface.set(surface);
        return surface == LakeLayer.NONE ? level.getMinBuildHeight() : surface;
    }

    @Unique
    private static final int ISLEWEAVER$CAVE_GRIP = 3;
    @Unique
    private static final ThreadLocal<int[]> isleweaver$caveFit = new ThreadLocal<>();

    @Unique
    private static boolean isleweaver$caveFits(StructurePiecesBuilder builder) {
        int[] fit = isleweaver$caveFit.get();
        return !builder.isEmpty() && (fit == null || fit[0] >= fit[1]);
    }

    // a cave may hang below its island, so it is raised until even its smallest shell reaches into the rock above it
    @ModifyArg(method = "generatePieces", index = 0, at = @At(value = "INVOKE",
            target = "Lorg/betterx/betterend/world/structures/piece/SulphuricCavePiece;<init>(Lnet/minecraft/core/BlockPos;FLnet/minecraft/util/RandomSource;)V"))
    private BlockPos isleweaver$caveOnIsland(BlockPos center, float radius, RandomSource random,
            @Local(argsOnly = true) Structure.GenerationContext context) {
        Integer surface = isleweaver$centerSurface.get();
        if (surface == null || surface == LakeLayer.NONE) return center;
        NoiseColumn column = context.chunkGenerator().getBaseColumn(center.getX(), center.getZ(), context.heightAccessor(),
                context.randomState());
        int min = context.heightAccessor().getMinBuildHeight();
        int bottom = surface - 1;
        while (bottom > min && !column.getBlock(bottom - 1).isAir()) bottom--;
        isleweaver$caveFit.set(new int[] {surface - bottom, Mth.ceil((radius + 5.0F) / 1.6F) + 4});
        int lowest = bottom + ISLEWEAVER$CAVE_GRIP - Mth.floor((radius * 0.5F + 5.0F) / 1.6F);
        if (center.getY() >= lowest) return center;
        if (LakeLayer.DEBUG) Isleweaver.LOGGER.info("[Isleweaver][cave] grip chunk={} y={}->{} island={}..{}",
                context.chunkPos(), center.getY(), lowest, bottom, surface);
        return new BlockPos(center.getX(), lowest, center.getZ());
    }

    // the rim test reads the center's layer, and a missing layer counts as a drop that rejects the lake
    @WrapOperation(method = "generatePieces", at = @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getBaseHeight(IILnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)I"))
    private int isleweaver$rimOnLayer(ChunkGenerator gen, int x, int z, Heightmap.Types type, LevelHeightAccessor level,
            RandomState random, Operation<Integer> op) {
        Integer center = isleweaver$centerSurface.get();
        if (center == null || center == LakeLayer.NONE) return op.call(gen, x, z, type, level, random);
        int surface = LakeLayer.columnSurfaceNear(gen, x, z, center - 1, level, random);
        return surface == LakeLayer.NONE ? level.getMinBuildHeight() : surface;
    }
}
