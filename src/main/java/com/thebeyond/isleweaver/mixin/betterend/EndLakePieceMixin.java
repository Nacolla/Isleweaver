package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

// the shore cut starts at the water level, so the lake opens with a beach and a slope that changes around its edge
@Pseudo
@Mixin(targets = "org.betterx.betterend.world.structures.piece.EndLakePiece", remap = false)
public abstract class EndLakePieceMixin {
    @Unique
    private static final SimplexNoise isleweaver$SHORE = new SimplexNoise(new LegacyRandomSource(15153L));

    @Shadow
    private BlockPos center;
    @Shadow
    private float radius;

    // room for the wider cut, still inside the piece's box (1.5 radius + 10)
    @ModifyConstant(method = "postProcess", constant = @Constant(doubleValue = 1.5))
    private double isleweaver$shoreReach(double factor, @Local(argsOnly = true) WorldGenLevel world) {
        return LakeLayer.isBeyond(world) && radius > 0 ? factor + 9.5 / radius : factor;
    }

    @ModifyExpressionValue(method = "postProcess", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lorg/betterx/betterend/noise/OpenSimplexNoise;eval(DDD)D"))
    private double isleweaver$shoreRadius(double noise, @Local(argsOnly = true) WorldGenLevel world,
            @Local BlockPos.MutableBlockPos pos) {
        if (!LakeLayer.isBeyond(world) || radius <= 0) return noise;
        int x = pos.getX(), z = pos.getZ();
        int rise = Math.min(pos.getY() - center.getY(), 5);
        double beach = 2.0 + 2.0 * isleweaver$unit(x * 0.05, z * 0.05);
        double maxRun = Math.min(3.0, (0.5 * radius + 5.5) / 5.0);
        double run = 1.8 + (maxRun - 1.8) * isleweaver$unit(x * 0.05 + 71.3, z * 0.05 - 19.7);
        return noise + (beach + rise * (run - 1.8)) / (0.25 * radius);
    }

    @Unique
    private static double isleweaver$unit(double x, double z) {
        return Mth.clamp(isleweaver$SHORE.getValue(x, z) * 0.5 + 0.5, 0.0, 1.0);
    }
}
