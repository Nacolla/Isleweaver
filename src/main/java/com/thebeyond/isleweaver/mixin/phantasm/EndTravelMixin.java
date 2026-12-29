package com.thebeyond.isleweaver.mixin.phantasm;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thebeyond.api.worldgen.BeyondTerrainState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.EndPlatformFeature;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {"net.lyof.phantasm.world.EndTravel", "net.lyof.phantasm.setup.ModGameEvents"})
public abstract class EndTravelMixin {
    private static final int FLOOR_ROWS = 16;

    @ModifyExpressionValue(method = "tryStartCutscene", at = @At(value = "FIELD",
            target = "Lnet/lyof/phantasm/config/ConfigEntries;beginCutscene:Z"))
    private static boolean isleweaver$skipOpeningOnBeyond(boolean enabled) {
        return enabled && !BeyondTerrainState.isActive();
    }

    @WrapMethod(method = "toOuterEnd")
    private static DimensionTransition isleweaver$skipOuterEndOnBeyond(ServerLevel end, Entity entity,
                                                                       Operation<DimensionTransition> original) {
        if (!BeyondTerrainState.isActive()) return original.call(end, entity);
        EndPlatformFeature.createEndPlatform(end, ServerLevel.END_SPAWN_POINT.below(), true);
        Vec3 arrival = ServerLevel.END_SPAWN_POINT.getBottomCenter();
        return new DimensionTransition(end, entity instanceof ServerPlayer ? arrival.subtract(0, 1, 0) : arrival,
                entity.getDeltaMovement(), Direction.WEST.toYRot(), entity.getXRot(),
                DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET));
    }

    @WrapOperation(method = {"toOuterEnd", "onPlayerChangedDimension"}, at = @At(value = "INVOKE",
            target = "Lnet/lyof/phantasm/mixin/access/EndGatewayBlockEntityAccessor;getExitPos("
                    + "Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"))
    private static BlockPos isleweaver$arriveOnAnIsland(Level end, BlockPos outerEnd, Operation<BlockPos> original) {
        BlockPos exit = original.call(end, outerEnd);
        return exit.getY() > end.getMinBuildHeight() + FLOOR_ROWS ? exit : outerEnd.above(3);
    }
}
