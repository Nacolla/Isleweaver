package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.Isleweaver;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import com.thebeyond.isleweaver.compat.betterend.TunnelPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@Pseudo
@Mixin(targets = "org.betterx.betterend.world.features.terrain.caves.TunelCaveFeature", remap = false)
public abstract class TunelCaveFeatureMixin implements TunnelPlan.Drawer {
    @Shadow
    private Set<BlockPos> generate(WorldGenLevel world, BlockPos center, RandomSource random) {
        throw new AssertionError();
    }

    @Shadow
    private boolean noWaterNear(WorldGenLevel world, BlockPos pos) {
        throw new AssertionError();
    }

    @Override
    public Set<BlockPos> isleweaver$draw(WorldGenLevel level, BlockPos corner) {
        return generate(level, corner, null);
    }

    @WrapMethod(method = "generate")
    private Set<BlockPos> isleweaver$digThePlan(WorldGenLevel world, BlockPos center, RandomSource random, Operation<Set<BlockPos>> original) {
        CarvingMask plan = LakeLayer.isBeyond(world) ? TunnelPlan.take(world.getChunk(center)) : null;
        // no plan means the tunnel is being drawn right now, or an older save finished this chunk's terrain without one
        if (plan == null) return original.call(world, center, random);
        Set<BlockPos> cells = plan.stream(new ChunkPos(center))
                .filter(pos -> world.getBlockState(pos).is(TunnelPlan.ROCK) && noWaterNear(world, pos))
                .collect(Collectors.toCollection(HashSet::new));
        cells.forEach(pos -> world.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS));
        if (TunnelPlan.DEBUG) {
            Isleweaver.LOGGER.info("[Isleweaver] tunnel chunk {} planned={} dug={}", new ChunkPos(center),
                    plan.stream(new ChunkPos(center)).count(), cells.size());
        }
        return cells;
    }

    @WrapWithCondition(method = "generate",
            at = @At(value = "INVOKE", target = "Ljava/util/Set;forEach(Ljava/util/function/Consumer;)V"))
    private boolean isleweaver$drawOnly(Set<BlockPos> cells, Consumer<BlockPos> dig, @Local(argsOnly = true) WorldGenLevel world,
            @Local(argsOnly = true) BlockPos center) {
        return !TunnelPlan.drawing(world, center);
    }

    // a chunk being drawn holds no water yet and may not read its neighbours
    @WrapMethod(method = "noWaterNear")
    private boolean isleweaver$dryWhileDrawing(WorldGenLevel world, BlockPos pos, Operation<Boolean> original) {
        return TunnelPlan.drawing(world, pos) || original.call(world, pos);
    }

    @WrapMethod(method = "hasCaves")
    private boolean isleweaver$decidedByPlan(WorldGenLevel world, BlockPos pos, Operation<Boolean> original) {
        return LakeLayer.isBeyond(world) || original.call(world, pos);
    }

    @ModifyExpressionValue(method = "place", at = @At(value = "INVOKE",
            target = "Lorg/betterx/betterend/world/features/terrain/caves/TunelCaveFeature;biomeMissingCaves("
                    + "Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean isleweaver$askedByPlan(boolean original, @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        return original && !LakeLayer.isBeyond(context.level());
    }

    @ModifyExpressionValue(method = "lambda$generate$0",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;lerp(FFF)F", ordinal = 2))
    private float isleweaver$closeTowardUndug(float original, @Local(argsOnly = true) WorldGenLevel world,
            @Local BlockPos.MutableBlockPos pos) {
        return LakeLayer.isBeyond(world) ? original - TunnelPlan.closing(world.getLevel(), pos.getX(), pos.getZ()) : original;
    }
}
