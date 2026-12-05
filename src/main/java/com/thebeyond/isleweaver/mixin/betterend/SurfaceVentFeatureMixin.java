package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

// the vent's nextInt(16) offset reaches 15 blocks past its layer's origin, centring it keeps the vent near the anchored layer
@Pseudo
@Mixin(targets = "org.betterx.betterend.world.features.terrain.SurfaceVentFeature", remap = false)
public abstract class SurfaceVentFeatureMixin {
    @ModifyExpressionValue(method = "place", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", ordinal = 0),
            @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", ordinal = 1)})
    private int isleweaver$centerOnOrigin(int offset, @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        return LakeLayer.isBeyond(context.level()) ? offset - 8 : offset;
    }
}
