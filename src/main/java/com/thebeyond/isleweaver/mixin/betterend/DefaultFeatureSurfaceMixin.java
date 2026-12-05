package com.thebeyond.isleweaver.mixin.betterend;

import com.thebeyond.isleweaver.compat.betterend.LayerAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// only answers while a feature from LayerAnchoredFeatureMixin is placing, every other caller keeps the heightmap
@Pseudo
@Mixin(targets = "org.betterx.bclib.api.v2.levelgen.features.features.DefaultFeature", remap = false)
public abstract class DefaultFeatureSurfaceMixin {
    @Inject(method = {"getYOnSurface", "getYOnSurfaceWG"}, at = @At("HEAD"), cancellable = true)
    private static void isleweaver$layerY(WorldGenLevel level, int x, int z, CallbackInfoReturnable<Integer> cir) {
        if (LayerAnchor.active()) cir.setReturnValue(LayerAnchor.surfaceY(level, x, z, level.getMinBuildHeight()));
    }

    @Inject(method = {"getPosOnSurface", "getPosOnSurfaceWG"}, at = @At("HEAD"), cancellable = true)
    private static void isleweaver$layerPos(WorldGenLevel level, BlockPos pos, CallbackInfoReturnable<BlockPos> cir) {
        if (!LayerAnchor.active()) return;
        int y = LayerAnchor.surfaceY(level, pos.getX(), pos.getZ(), level.getMinBuildHeight());
        cir.setReturnValue(new BlockPos(pos.getX(), y, pos.getZ()));
    }
}
