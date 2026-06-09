package com.thebeyond.isleweaver.mixin.betterend;

import com.thebeyond.isleweaver.compat.betterend.BetterEndYGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets = "org.betterx.betterend.world.features.terrain.caves.EndCaveFeatures", remap = false)
public abstract class EndCaveFeaturesMixin {
    @ModifyConstant(method = "findPos", constant = @Constant(intValue = 5))
    private int convergence$caveScanFloor(int original) {
        return BetterEndYGate.dimFloor(original);
    }

    @ModifyConstant(method = "findPos", constant = @Constant(intValue = 10))
    private int convergence$caveReject(int original) {
        return BetterEndYGate.dimFloor(original);
    }
}
