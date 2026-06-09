package com.thebeyond.isleweaver.mixin.betterend;

import com.thebeyond.isleweaver.compat.betterend.BetterEndYGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Constant;

@Pseudo
@Mixin(targets = "org.betterx.betterend.world.features.terrain.caves.CaveChunkPopulatorFeature", remap = false)
public abstract class CaveChunkPopulatorFeatureMixin {
    @ModifyConstant(method = "fillSets", constant = @Constant(intValue = 1))
    private int convergence$caveScanFloor(int original) {
        return BetterEndYGate.dimFloor(original);
    }
}
