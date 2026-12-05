package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.BetterEndYGate;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import java.util.HashSet;
import java.util.Set;

// Better End's caves assume the vanilla End floor near y=0, so every cave scan floor and gate counts from the dimension's min Y
@Pseudo
@Mixin(targets = {
        "org.betterx.betterend.world.features.terrain.caves.EndCaveFeatures",
        "org.betterx.betterend.world.features.terrain.caves.CaveChunkPopulatorFeature",
        "org.betterx.betterend.world.features.terrain.caves.TunelCaveFeature"}, remap = false)
public abstract class CaveFloorMixin {
    private static final ThreadLocal<long[]> isleweaver$carvedChunk = ThreadLocal.withInitial(() -> new long[]{Long.MIN_VALUE, 0L});

    @ModifyConstant(method = "findPos", constant = @Constant(intValue = 5))
    private int isleweaver$findPosFloor(int original) {
        return BetterEndYGate.dimFloor(original);
    }

    @ModifyConstant(method = "findPos", constant = @Constant(intValue = 10))
    private int isleweaver$findPosReject(int original) {
        return BetterEndYGate.dimFloor(original);
    }

    @ModifyConstant(method = "fillSets", constant = @Constant(intValue = 1))
    private int isleweaver$fillSetsFloor(int original) {
        return BetterEndYGate.dimFloor(original);
    }

    @ModifyExpressionValue(method = "lambda$generate$0", at = @At(value = "CONSTANT", args = "intValue=0"))
    private int isleweaver$tunnelFloor(int original, @Local(argsOnly = true) WorldGenLevel world) {
        return LakeLayer.isBeyond(world) ? world.getMinBuildHeight() : original;
    }

    // every layer copy of tunel_cave carves the whole chunk column, so only the chunk's first copy runs the noise
    @WrapMethod(method = "generate(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)Ljava/util/Set;")
    private Set<BlockPos> isleweaver$carveOncePerChunk(WorldGenLevel world, BlockPos center, RandomSource random,
            Operation<Set<BlockPos>> original) {
        if (!LakeLayer.isBeyond(world)) return original.call(world, center, random);
        long chunk = ChunkPos.asLong(center.getX() >> 4, center.getZ() >> 4);
        long level = System.identityHashCode(world.getLevel());
        long[] last = isleweaver$carvedChunk.get();
        if (last[0] == chunk && last[1] == level) return new HashSet<>();
        last[0] = chunk;
        last[1] = level;
        return original.call(world, center, random);
    }
}
