package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// the nest scan runs from the column top down to y=1, so each layer copy searches its own open space instead, at any depth
@Pseudo
@Mixin(targets = "org.betterx.betterend.world.features.SilkMothNestFeature", remap = false)
public abstract class SilkMothNestFeatureMixin {
    @Unique
    private static final int REACH = 64;

    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/WorldGenLevel;getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I"))
    private int isleweaver$canopyTop(WorldGenLevel level, Heightmap.Types type, int x, int z, Operation<Integer> op,
            @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        int top = op.call(level, type, x, z);
        if (!LakeLayer.isBeyond(level)) return top;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, context.origin().getY(), z);
        for (int y = pos.getY(); y < Math.min(top, pos.getY() + REACH); y++) {
            if (isleweaver$terrain(level, pos.setY(y))) return y - 1;
        }
        return Math.min(top, pos.getY() + REACH);
    }

    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lorg/betterx/bclib/util/BlocksHelper;upRay(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;I)I"))
    private int isleweaver$layerGround(LevelAccessor level, BlockPos from, int maxDist, Operation<Integer> op,
            @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        if (!LakeLayer.isBeyond(context.level())) return op.call(level, from, maxDist);
        int y0 = context.origin().getY();
        int floor = Math.max(y0 - REACH, level.getMinBuildHeight());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(from.getX(), y0 - 1, from.getZ());
        for (int y = y0 - 1; y >= floor; y--) {
            if (isleweaver$terrain(level, pos.setY(y))) return y;
        }
        return floor - 1;
    }

    // leaves, logs, plants and nests hang inside the open space, only opaque ground ends it
    @Unique
    private static boolean isleweaver$terrain(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isSolidRender(level, pos) && !state.is(BlockTags.LOGS);
    }
}
