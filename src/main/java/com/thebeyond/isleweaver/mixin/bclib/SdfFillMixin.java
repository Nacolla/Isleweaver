package com.thebeyond.isleweaver.mixin.bclib;

import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import com.thebeyond.isleweaver.compat.betterend.TunnelPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.function.Function;

@Pseudo
@Mixin(targets = "org.betterx.bclib.sdf.SDF", remap = false)
public abstract class SdfFillMixin {
    @Shadow
    private Function<BlockState, Boolean> canReplace;

    // a shape that only swaps rock, like an ore layer, would have left the tunnel open, so it takes nothing from the plan
    @Inject(method = "fillRecursive(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;)V",
            at = @At("TAIL"))
    private void isleweaver$keepOutOfTunnelPlans(ServerLevelAccessor world, BlockPos start, CallbackInfo ci,
            @Local(ordinal = 0) Map<BlockPos, ?> filled) {
        if (world instanceof WorldGenRegion region && LakeLayer.isBeyond(region) && canReplace.apply(Blocks.CAVE_AIR.defaultBlockState())) {
            TunnelPlan.release(region, filled.keySet());
        }
    }
}
