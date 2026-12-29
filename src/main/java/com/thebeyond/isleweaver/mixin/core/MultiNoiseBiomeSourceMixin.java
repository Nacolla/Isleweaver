package com.thebeyond.isleweaver.mixin.core;

import com.thebeyond.isleweaver.compat.EndBiomeInjector;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiNoiseBiomeSource.class)
public abstract class MultiNoiseBiomeSourceMixin {

    @Inject(method = "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",
            at = @At("RETURN"), cancellable = true)
    private void isleweaver$injectBiomes(int x, int y, int z, Climate.Sampler sampler,
                                          CallbackInfoReturnable<Holder<Biome>> cir) {
        EndBiomeInjector.VanillaEndHolders holders = EndBiomeInjector.vanillaEndHolders;
        if (holders == null || holders.source != (Object) this || holders.observing()) return;
        Holder<Biome> ours = holders.replacing(cir.getReturnValue(), x, y, z, sampler);
        if (ours != null) cir.setReturnValue(ours);
    }
}
