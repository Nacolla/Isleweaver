package com.thebeyond.isleweaver.mixin.phantasm;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import com.thebeyond.isleweaver.compat.phantasm.Underside;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.lyof.phantasm.world.feature.OblivineFeature")
public abstract class OblivineFeatureMixin {
    private static final ResourceLocation OBLIVION = ResourceLocation.fromNamespaceAndPath("phantasm", "oblivion");

    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;atY(I)Lnet/minecraft/core/BlockPos;"))
    private BlockPos isleweaver$hangFromOwnIsland(BlockPos origin, int y, Operation<BlockPos> original,
                                                  @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        if (!LakeLayer.isBeyond(context.chunkGenerator())) return original.call(origin, y);
        Block oblivion = BuiltInRegistries.BLOCK.get(OBLIVION);
        return original.call(origin, Underside.below(context.level(), origin, state -> state.is(oblivion)));
    }

    @ModifyExpressionValue(method = "place", at = @At(value = "CONSTANT", args = "intValue=250"))
    private int isleweaver$ceilingOfTheWorld(int limit, @Local(argsOnly = true) FeaturePlaceContext<?> context) {
        return LakeLayer.isBeyond(context.chunkGenerator()) ? context.level().getMaxBuildHeight() - 6 : limit;
    }
}
