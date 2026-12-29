package com.thebeyond.isleweaver.mixin.phantasm;

import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Pair;
import com.thebeyond.api.worldgen.BeyondTerrainState;
import com.thebeyond.isleweaver.compat.phantasm.ThinIslandRules;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.stream.IntStream;

@Pseudo
@Mixin(targets = "net.lyof.phantasm.world.biome.surface.ModMaterialRules")
public abstract class ModMaterialRulesMixin {
    private static final int APART = 64;

    @WrapOperation(method = "createBiomeRules", at = @At(value = "INVOKE",
            target = "Lnet/lyof/phantasm/world/biome/EndDataCompat;getCustomRules()Ljava/util/List;"))
    private static List<Pair<ResourceLocation, JsonObject>> isleweaver$fitThinIslands(
            Operation<List<Pair<ResourceLocation, JsonObject>>> original) {
        List<Pair<ResourceLocation, JsonObject>> rules = original.call();
        return BeyondTerrainState.isActive() ? ThinIslandRules.fit(rules) : rules;
    }

    @WrapOperation(method = "createRawPurpurRules", at = @At(value = "INVOKE",
            target = "Lnet/lyof/phantasm/world/biome/surface/ModMaterialRules;createStripe("
                    + "IILnet/minecraft/resources/ResourceKey;D)Lnet/minecraft/world/level/levelgen/SurfaceRules$RuleSource;"))
    private static SurfaceRules.RuleSource isleweaver$stripesUpTheIslands(int index, int start,
            ResourceKey<NormalNoise.NoiseParameters> noise, double threshold, Operation<SurfaceRules.RuleSource> original) {
        if (!BeyondTerrainState.isActive()) return original.call(index, start, noise, threshold);
        return SurfaceRules.sequence(IntStream.rangeClosed(-4, 4)
                .mapToObj(k -> original.call(index, start + k * APART, noise, threshold))
                .toArray(SurfaceRules.RuleSource[]::new));
    }

    @WrapOperation(method = "createRawPurpurRules", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/SurfaceRules;not("
                    + "Lnet/minecraft/world/level/levelgen/SurfaceRules$ConditionSource;)"
                    + "Lnet/minecraft/world/level/levelgen/SurfaceRules$ConditionSource;"))
    private static SurfaceRules.ConditionSource isleweaver$stripesInPhantasmBiomes(
            SurfaceRules.ConditionSource centre, Operation<SurfaceRules.ConditionSource> original) {
        return BeyondTerrainState.isActive() ? SurfaceRules.isBiome(isleweaver$biome("dreaming_den"),
                isleweaver$biome("acidburnt_abysses")) : original.call(centre);
    }

    private static ResourceKey<Biome> isleweaver$biome(String name) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("phantasm", name));
    }
}
