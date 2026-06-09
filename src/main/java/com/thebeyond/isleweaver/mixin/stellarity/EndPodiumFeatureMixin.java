package com.thebeyond.isleweaver.mixin.stellarity;

import com.thebeyond.api.worldgen.BeyondTerrainState;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EndPodiumFeature.class)
public class EndPodiumFeatureMixin {

    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void convergence$skipVanillaPodiumInStellarityCombo(
            FeaturePlaceContext<NoneFeatureConfiguration> ctx,
            CallbackInfoReturnable<Boolean> cir) {

        if (!BeyondTerrainState.isActive()) {
            return;
        }
        if (!ModList.get().isLoaded("stellarity") || !ModList.get().isLoaded("betterend")) {
            return;
        }

        cir.setReturnValue(false);
    }
}
