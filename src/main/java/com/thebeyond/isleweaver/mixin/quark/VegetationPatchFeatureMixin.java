package com.thebeyond.isleweaver.mixin.quark;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.common.registry.BeyondTags;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.VegetationPatchFeature;
import net.minecraft.world.level.levelgen.feature.configurations.VegetationPatchConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VegetationPatchFeature.class)
public abstract class VegetationPatchFeatureMixin {
    @Unique
    private static final TagKey<Block> isleweaver$COVERED = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("isleweaver", "covered_by_ground_patches"));

    @ModifyExpressionValue(method = "placeGroundPatch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/WorldGenLevel;isStateAtPosition(Lnet/minecraft/core/BlockPos;Ljava/util/function/Predicate;)Z"))
    private boolean isleweaver$coverWeeds(boolean answer, @Local(argsOnly = true) WorldGenLevel level, @Local(argsOnly = true) VegetationPatchConfiguration config, @Local(ordinal = 0) BlockPos.MutableBlockPos cursor) {
        if (config.replaceable != BeyondTags.END_DECORATOR_REPLACEABLE || !LakeLayer.isBeyond(level) || !level.getBlockState(cursor).is(isleweaver$COVERED)) return answer;
        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 2);
        return !answer;
    }
}
