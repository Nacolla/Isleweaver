package com.thebeyond.isleweaver.mixin.core;

import com.thebeyond.api.worldgen.BeyondTerrainState;
import com.thebeyond.isleweaver.compat.EndBiomeInjector;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TheEndBiomeSource.class, priority = 500)
public class TheEndBiomeSourceMixin {

    @Inject(method = "getNoiseBiome", at = @At("HEAD"), cancellable = true)
    private void isleweaver$injectAheadOfWover(int x, int y, int z, Climate.Sampler sampler,
                                               CallbackInfoReturnable<Holder<Biome>> cir) {
        if (BeyondTerrainState.isActive()) return;

        EndBiomeInjector.VanillaEndHolders holders = EndBiomeInjector.vanillaEndHolders;
        if (holders == null || !holders.behindWover) return;

        int sectionX = SectionPos.blockToSectionCoord(QuartPos.toBlock(x));
        int sectionZ = SectionPos.blockToSectionCoord(QuartPos.toBlock(z));
        double erosion = sampler.erosion().compute(new DensityFunction.SinglePointContext(
                (sectionX * 2 + 1) * 8, QuartPos.toBlock(y), (sectionZ * 2 + 1) * 8));
        Holder<Biome> ours = holders.pick(x, y, z, sampler, erosion < -0.21875);
        if (ours != null) cir.setReturnValue(ours);
    }

    @Inject(method = "getNoiseBiome", at = @At("RETURN"), cancellable = true)
    private void isleweaver$injectBiomes(int x, int y, int z, Climate.Sampler sampler,
                                          CallbackInfoReturnable<Holder<Biome>> cir) {
        if (BeyondTerrainState.isActive()) return;

        EndBiomeInjector.VanillaEndHolders holders = EndBiomeInjector.vanillaEndHolders;
        if (holders == null || holders.observing()) return;

        Holder<Biome> ours = holders.replacing(cir.getReturnValue(), x, y, z, sampler);
        if (ours != null) cir.setReturnValue(ours);
    }
}
