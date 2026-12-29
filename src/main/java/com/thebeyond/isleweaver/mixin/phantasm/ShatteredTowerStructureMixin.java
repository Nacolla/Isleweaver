package com.thebeyond.isleweaver.mixin.phantasm;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.lyof.phantasm.world.feature.ShatteredTowerStructure")
public abstract class ShatteredTowerStructureMixin {
    private static final int FOOT = 4;
    private static final int STOREY = 7;
    private static final int ROOM_OVER_ROOF = 6;

    @WrapOperation(method = {"place", "putStairs"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/WorldGenLevel;getMinBuildHeight()I"))
    private int isleweaver$footOverTheFloor(WorldGenLevel level, Operation<Integer> original) {
        return original.call(level) + (LakeLayer.isBeyond(level) ? FOOT : 0);
    }

    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/valueproviders/IntProvider;sample(Lnet/minecraft/util/RandomSource;)I"))
    private int isleweaver$roofUnderTheCeiling(IntProvider count, RandomSource random, Operation<Integer> original,
                                               @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        int height = original.call(count, random);
        if (!LakeLayer.isBeyond(context.chunkGenerator())) return height;
        int roof = Math.floorDiv(context.level().getMaxBuildHeight() - ROOM_OVER_ROOF, STOREY) * STOREY;
        return Math.min(height, roof - 1 - context.origin().getY());
    }

    @WrapOperation(method = "putStairs", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;getY()I", ordinal = 1))
    private int isleweaver$doorAtTheFoot(BlockPos center, Operation<Integer> original,
                                         @Local(argsOnly = true) WorldGenLevel level) {
        return original.call(center) - (LakeLayer.isBeyond(level) ? level.getMinBuildHeight() + FOOT : 0);
    }

    @ModifyExpressionValue(method = "place", at = @At(value = "CONSTANT", args = "intValue=70"))
    private int isleweaver$cryOverTheGround(int from, @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        return isleweaver$overTheGround(context, from);
    }

    @ModifyExpressionValue(method = "place", at = @At(value = "CONSTANT", args = "doubleValue=70.0"))
    private double isleweaver$cryOverTheGround(double from, @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        return isleweaver$overTheGround(context, (int) from);
    }

    private static int isleweaver$overTheGround(FeaturePlaceContext<?> context, int from) {
        if (!LakeLayer.isBeyond(context.chunkGenerator())) return from;
        return Math.min(context.origin().getY() + 10, context.level().getMaxBuildHeight() - 40);
    }
}
