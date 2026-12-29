package com.thebeyond.isleweaver.mixin.phantasm;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import com.thebeyond.isleweaver.compat.phantasm.Underside;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "net.lyof.phantasm.world.feature.CeilingBoulderFeature",
        "net.lyof.phantasm.world.feature.CeilingSpikeFeature",
        "net.lyof.phantasm.world.feature.ChoralFeature"})
public abstract class HangingFeatureMixin {
    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;atY(I)Lnet/minecraft/core/BlockPos;"))
    private BlockPos isleweaver$hangFromOwnIsland(BlockPos origin, int y, Operation<BlockPos> original,
                                                  @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        if (!LakeLayer.isBeyond(context.chunkGenerator())) return original.call(origin, y);
        return original.call(origin, Underside.below(context.level(), origin, state -> state.is(Underside.GROWABLE)));
    }
}
