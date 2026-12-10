package com.thebeyond.isleweaver.mixin.echovoids;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thebeyond.isleweaver.compat.echovoids.HeightRangeColumn;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(HeightRangePlacement.class)
public abstract class HeightRangePlacementColumnMixin {
    @WrapOperation(method = "getPositions", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/heightproviders/HeightProvider;sample(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;)I"))
    private int isleweaver$spanColumn(HeightProvider height, RandomSource random, WorldGenerationContext frame,
                                      Operation<Integer> original) {
        int y = HeightRangeColumn.sample(this, random, frame);
        return y != Integer.MIN_VALUE ? y : original.call(height, random, frame);
    }
}
