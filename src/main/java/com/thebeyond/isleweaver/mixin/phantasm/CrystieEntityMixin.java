package com.thebeyond.isleweaver.mixin.phantasm;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "net.lyof.phantasm.entity.custom.CrystieEntity",
        "net.lyof.phantasm.entities.custom.CrystieEntity"})
public abstract class CrystieEntityMixin {
    @ModifyReturnValue(method = "checkCrystieSpawnRules", at = @At("RETURN"))
    private static boolean isleweaver$overTheHighestIsland(boolean allowed, @Local(argsOnly = true) LevelAccessor level,
                                                           @Local(argsOnly = true) BlockPos pos) {
        if (!(level instanceof WorldGenLevel end) || !LakeLayer.isBeyond(end)) return allowed;
        int over = pos.getY() - level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) + 1;
        return over >= 5 && over <= 24;
    }
}
