package com.thebeyond.isleweaver.mixin.quark;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import com.thebeyond.isleweaver.compat.quark.SpireSeat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Quark reads the biome at Y 256, which is usually void above the Beyond's islands, so here it is read where the spire lands
@Pseudo
@Mixin(targets = "org.violetmoon.quark.content.world.gen.SpiralSpireGenerator", remap = false)
public abstract class SpiralSpireGeneratorMixin {

    @Shadow(remap = false)
    public abstract void makeSpike(WorldGenRegion world, ChunkGenerator chunk, Random rand, BlockPos pos);

    private static Field isleweaver$biomesField;
    private static Field isleweaver$radiusField;
    private static Method isleweaver$canSpawnMethod;
    private static boolean isleweaver$reflectInit;
    private static boolean isleweaver$reflectOk;

    private static synchronized boolean isleweaver$initReflect() {
        if (isleweaver$reflectInit) return isleweaver$reflectOk;
        isleweaver$reflectInit = true;
        try {
            Class<?> module = Class.forName("org.violetmoon.quark.content.world.module.SpiralSpiresModule");
            isleweaver$biomesField = module.getField("biomes");
            isleweaver$radiusField = module.getField("radius");
            isleweaver$canSpawnMethod = isleweaver$biomesField.getType().getMethod("canSpawn", Holder.class);
            isleweaver$reflectOk = true;
        } catch (Throwable t) {
            isleweaver$reflectOk = false;
        }
        return isleweaver$reflectOk;
    }

    @ModifyExpressionValue(method = "makeSpike", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 0))
    private int isleweaver$fitUnderRoof(int extra, WorldGenRegion world, ChunkGenerator generator, Random random, BlockPos pos) {
        return LakeLayer.isBeyond(world) ? Math.min(extra, SpireSeat.highest(world) - pos.getY()) : extra;
    }

    @Inject(
        method = "generateChunkPart(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/ChunkGenerator;Ljava/util/Random;Lnet/minecraft/core/BlockPos;Lnet/minecraft/server/level/WorldGenRegion;)V",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void isleweaver$sampleBiomeAtLandingY(
            BlockPos src, ChunkGenerator generator, Random random,
            BlockPos chunkCorner, WorldGenRegion world, CallbackInfo ci) {

        if (!isleweaver$initReflect()) return;

        int radius;
        Object biomesConfig;
        try {
            radius = isleweaver$radiusField.getInt(null);
            biomesConfig = isleweaver$biomesField.get(null);
        } catch (Throwable t) {
            return;
        }

        // the same test as Quark's, since without its random draw the spires would land on other spots
        double dist = (chunkCorner.distSqr(src)) / ((16 * radius) * (16 * radius));
        if (dist > 0.5 && random.nextDouble() < (1.5F - dist)) {
            ci.cancel();
            return;
        }

        BlockPos pos = chunkCorner.offset(random.nextInt(16), 256, random.nextInt(16));

        boolean beyond = LakeLayer.isBeyond(world);
        if (beyond) pos = SpireSeat.ground(world, pos.getX(), pos.getZ());
        while (pos != null && world.getBlockState(pos).getBlock() != Blocks.END_STONE) {
            pos = pos.below();
            if (pos.getY() < 10) pos = null;
        }
        if (pos == null) {
            ci.cancel();
            return;
        }

        Holder<Biome> biome = world.getBiomeManager().getBiome(pos);
        boolean ok;
        try {
            ok = (Boolean) isleweaver$canSpawnMethod.invoke(biomesConfig, biome);
        } catch (Throwable t) {
            ok = false;
        }
        if (!ok) {
            ci.cancel();
            return;
        }

        if (beyond) pos = SpireSeat.find(world, pos, random);
        if (pos != null) makeSpike(world, generator, random, pos);
        ci.cancel();
    }
}
