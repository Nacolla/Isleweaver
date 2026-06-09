package com.thebeyond.isleweaver.mixin.bclib;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.thebeyond.isleweaver.compat.betterend.BetterEndYGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "org.betterx.bclib.api.v2.levelgen.structures.TemplateStructure", remap = false)
public abstract class TemplateStructureMixin {
    @ModifyExpressionValue(
        method = "findGenerationPoint",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getSeaLevel()I"
        )
    )
    private int convergence$lowerSeaLevelFloor(int original) {
        return BetterEndYGate.dimFloor(original);
    }
}
