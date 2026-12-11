package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.BetterEndYGate;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

// Better End's caves assume the vanilla End floor near y=0, so every cave scan floor and gate counts from the dimension's min Y
@Pseudo
@Mixin(targets = {
        "org.betterx.betterend.world.features.terrain.caves.EndCaveFeatures",
        "org.betterx.betterend.world.features.terrain.caves.CaveChunkPopulatorFeature",
        "org.betterx.betterend.world.features.terrain.caves.TunelCaveFeature"}, remap = false)
public abstract class CaveFloorMixin {
    @ModifyConstant(method = "findPos", constant = @Constant(intValue = 5))
    private int isleweaver$findPosFloor(int original) {
        return BetterEndYGate.dimFloor(original);
    }

    @ModifyConstant(method = "findPos", constant = @Constant(intValue = 10))
    private int isleweaver$findPosReject(int original) {
        return BetterEndYGate.dimFloor(original);
    }

    @ModifyConstant(method = "fillSets", constant = @Constant(intValue = 1))
    private int isleweaver$fillSetsFloor(int original) {
        return BetterEndYGate.dimFloor(original);
    }

    @ModifyExpressionValue(method = "lambda$generate$0", at = @At(value = "CONSTANT", args = "intValue=0"))
    private int isleweaver$tunnelFloor(int original, @Local(argsOnly = true) WorldGenLevel world) {
        return LakeLayer.isBeyond(world) ? world.getMinBuildHeight() : original;
    }
}
