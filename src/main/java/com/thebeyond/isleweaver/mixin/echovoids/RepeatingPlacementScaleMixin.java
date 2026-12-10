package com.thebeyond.isleweaver.mixin.echovoids;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.echovoids.HeightRangeColumn;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.RepeatingPlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RepeatingPlacement.class)
public abstract class RepeatingPlacementScaleMixin {
    @ModifyExpressionValue(method = "getPositions", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/placement/RepeatingPlacement;count(Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;)I"))
    private int isleweaver$scaleToColumn(int count, @Local(argsOnly = true) PlacementContext context,
                                         @Local(argsOnly = true) RandomSource random) {
        return HeightRangeColumn.scale(this, count, context, random);
    }
}
