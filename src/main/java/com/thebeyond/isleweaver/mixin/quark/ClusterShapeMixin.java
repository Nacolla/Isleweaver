package com.thebeyond.isleweaver.mixin.quark;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.thebeyond.isleweaver.compat.quark.IslandSeat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "org.violetmoon.zeta.world.generator.multichunk.ClusterShape", remap = false)
public abstract class ClusterShapeMixin {
    @Shadow @Final private BlockPos src;
    @Shadow @Final private Vec3 radius;

    @Shadow public abstract boolean isInside(BlockPos pos);
    @Shadow public abstract int getLowerBound();

    @ModifyVariable(method = "isInside", at = @At("HEAD"), argsOnly = true)
    private BlockPos isleweaver$shapeOnIsland(BlockPos pos) {
        return src instanceof IslandSeat seat ? seat.inShape(pos, radius.y) : pos;
    }

    @ModifyReturnValue(method = "getUpperBound", at = @At("RETURN"))
    private int isleweaver$skipWithoutRoom(int upper) {
        return src instanceof IslandSeat seat && !seat.fits(this::isInside, radius) ? getLowerBound() : upper;
    }
}
