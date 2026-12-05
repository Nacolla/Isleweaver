package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.BetterEndYGate;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

// the y<10 gate and the water-descent floor count from the dimension floor, the 25-block depth test stays Better End's own
@Pseudo
@Mixin(targets = "org.betterx.betterend.world.features.terrain.GeyserFeature", remap = false)
public abstract class GeyserFeatureMixin {
    @ModifyExpressionValue(method = "place", at = @At(value = "CONSTANT", args = "intValue=10", ordinal = 0))
    private int isleweaver$geyserYGate(int original, @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        return LakeLayer.isBeyond(context.level()) ? BetterEndYGate.dimRelative(original) : original;
    }

    @ModifyExpressionValue(method = "place", at = @At(value = "CONSTANT", args = "intValue=5", ordinal = 0))
    private int isleweaver$geyserWaterFloor(int original, @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        return LakeLayer.isBeyond(context.level()) ? BetterEndYGate.dimRelative(original) : original;
    }
}
