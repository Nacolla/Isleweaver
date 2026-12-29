package com.thebeyond.isleweaver.mixin.quark;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.levelgen.Heightmap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "org.violetmoon.quark.content.world.gen.ChorusVegetationGenerator", remap = false)
public abstract class ChorusVegetationGeneratorMixin {
    @ModifyExpressionValue(method = "generateChunkPart", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;offset(III)Lnet/minecraft/core/BlockPos;"))
    private BlockPos isleweaver$startAtIslandTop(BlockPos drawn, @Local(argsOnly = true) WorldGenRegion level) {
        return LakeLayer.isBeyond(level) ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, drawn) : drawn;
    }
}
