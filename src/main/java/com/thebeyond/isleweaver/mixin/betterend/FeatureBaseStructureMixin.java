package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thebeyond.api.worldgen.BeyondEndBiomeSourceApi;
import com.thebeyond.api.worldgen.BeyondTerrainState;
import com.thebeyond.api.compat.PancakeScan;
import com.thebeyond.isleweaver.Isleweaver;
import com.thebeyond.isleweaver.compat.betterend.BetterEndYGate;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import com.thebeyond.isleweaver.compat.betterend.MushroomAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.Set;

// stubs the mountain to zero pieces and prefetches one spot per chunk, so the biome check and placement share a Voronoi cell
@Pseudo
@Mixin(targets = "org.betterx.betterend.world.structures.features.FeatureBaseStructure", remap = false)
public abstract class FeatureBaseStructureMixin {
    private static final ResourceLocation MOUNTAIN_TYPE_ID =
            ResourceLocation.fromNamespaceAndPath("betterend", "mountain");
    private static final ResourceLocation GLOWSHROOM_TYPE_ID =
            ResourceLocation.fromNamespaceAndPath("betterend", "giant_mossy_glowshroom");
    private static final ResourceLocation PAINTED_MOUNTAIN_TYPE_ID =
            ResourceLocation.fromNamespaceAndPath("betterend", "painted_mountain");
    // starts whose pieces MegaLakeStructureMixin and EndLakeStructureMixin seat on the spot's layer
    private static final Set<ResourceLocation> SEATED_TYPE_IDS = Set.of(
            ResourceLocation.fromNamespaceAndPath("betterend", "megalake"),
            ResourceLocation.fromNamespaceAndPath("betterend", "megalake_small"),
            ResourceLocation.fromNamespaceAndPath("betterend", "end_lake"),
            ResourceLocation.fromNamespaceAndPath("betterend", "end_lake_normal"),
            ResourceLocation.fromNamespaceAndPath("betterend", "end_lake_rare"),
            ResourceLocation.fromNamespaceAndPath("betterend", "sulphuric_cave"));
    private static final ThreadLocal<int[]> isleweaver$stubSpot = new ThreadLocal<>();
    private static final ThreadLocal<int[]> isleweaver$ownSpot = new ThreadLocal<>();

    private static volatile boolean isleweaver$ceilingLogged;

    @ModifyExpressionValue(method = "findGenerationPoint", at = @At(value = "CONSTANT", args = "intValue=10"))
    private int isleweaver$relativizeYFloor(int original) {
        return BetterEndYGate.dimRelative(original);
    }

    // BetterEnd 21.0.40+ tests the biome at the world ceiling, void on Beyond terrain, vanilla still tests the start's own biome
    @Inject(method = "mayStartInBiome", at = @At("HEAD"), cancellable = true)
    private static void isleweaver$skipCeilingBiomeCheck(
            Structure.GenerationContext context, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!BeyondTerrainState.isActive()) return;
        if (!(context.chunkGenerator().getBiomeSource() instanceof BeyondEndBiomeSourceApi)) return;
        if (!isleweaver$ceilingLogged) {
            isleweaver$ceilingLogged = true;
            Isleweaver.LOGGER.info("[Isleweaver] Beyond owns minecraft:the_end, skipping Better End's ceiling biome pre-check "
                    + "(the structure's own start biome is still checked).");
        }
        cir.setReturnValue(true);
    }

    @Inject(method = "findGenerationPoint", at = @At("HEAD"), cancellable = true)
    private void isleweaver$prefetchSpotAndRedirectMountain(
            Structure.GenerationContext context,
            CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        if (!LakeLayer.isBeyond(context.chunkGenerator()) || cir.isCancelled()) return;

        Structure self = (Structure) (Object) this;
        ResourceLocation typeId = BuiltInRegistries.STRUCTURE_TYPE.getKey(self.type());
        if (typeId == null) return;
        boolean isMountain = MOUNTAIN_TYPE_ID.equals(typeId);
        boolean needsSpot = isMountain
                || GLOWSHROOM_TYPE_ID.equals(typeId)
                || PAINTED_MOUNTAIN_TYPE_ID.equals(typeId);
        if (!needsSpot) return;

        ChunkPos chunkPos = context.chunkPos();

        // bail only if the chunk has no foggy solid surface, otherwise a mid-air 3D-biome match would float a mushroom
        if (GLOWSHROOM_TYPE_ID.equals(typeId)) {
            int[] mush = MushroomAnchor.computeFoggySpot(
                    context.chunkGenerator(), chunkPos.x, chunkPos.z,
                    context.heightAccessor(), context.randomState());
            if (mush == null) {
                cir.setReturnValue(Optional.empty());
            }
            isleweaver$ownSpot.set(mush);
            return;
        }

        int[] spot = PancakeScan.pickEndBiomeSpotInChunk(
                context.chunkGenerator(), chunkPos.x, chunkPos.z,
                context.heightAccessor(), context.randomState(), self.biomes());

        if (isMountain) {
            if (spot == null) {
                cir.setReturnValue(Optional.empty());
            } else {
                BlockPos pos = new BlockPos(spot[0], spot[1], spot[2]);
                cir.setReturnValue(Optional.of(new Structure.GenerationStub(pos, builder -> {})));
            }
            return;
        }
        isleweaver$ownSpot.set(spot);
    }

    @Inject(method = "findGenerationPoint", at = @At("RETURN"))
    private void isleweaver$forgetOwnSpot(
            Structure.GenerationContext context, CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        isleweaver$ownSpot.remove();
    }

    @WrapOperation(
        method = "getGenerationHeight",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getFirstOccupiedHeight(IILnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)I")
    )
    private static int isleweaver$readSpotYForSpawnCheck(
            ChunkGenerator gen, int x, int z, Heightmap.Types type,
            LevelHeightAccessor level, RandomState random, Operation<Integer> op) {
        int[] spot = isleweaver$ownSpot.get();
        return spot != null ? spot[1] : op.call(gen, x, z, type, level, random);
    }

    @Redirect(
        method = "getGenerationHeight",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos$MutableBlockPos;set(III)Lnet/minecraft/core/BlockPos$MutableBlockPos;")
    )
    private static BlockPos.MutableBlockPos isleweaver$pinResultToSpot(
            BlockPos.MutableBlockPos self, int x, int y, int z) {
        int[] spot = isleweaver$ownSpot.get();
        return spot != null ? self.set(spot[0], y, spot[2]) : self.set(x, y, z);
    }

    // lakes and the sulphuric cave check their biome on its own layer, and a lake no layer sample finds keeps Better End's stub
    @WrapMethod(method = "findGenerationPoint")
    private Optional<Structure.GenerationStub> isleweaver$stubOnBiomeLayer(Structure.GenerationContext context,
            Operation<Optional<Structure.GenerationStub>> original) {
        if (!LakeLayer.isBeyond(context.chunkGenerator())) return original.call(context);
        Structure self = (Structure) (Object) this;
        ResourceLocation typeId = BuiltInRegistries.STRUCTURE_TYPE.getKey(self.type());
        if (typeId == null || !SEATED_TYPE_IDS.contains(typeId)) return original.call(context);
        ChunkPos chunk = context.chunkPos();
        int[] spot = PancakeScan.pickEndBiomeSpotInChunk(context.chunkGenerator(), chunk.x, chunk.z,
                context.heightAccessor(), context.randomState(), self.biomes());
        if (spot == null && typeId.getPath().startsWith("end_lake")) {
            if (LakeLayer.DEBUG) Isleweaver.LOGGER.info("[Isleweaver][lake] no spot chunk={}", chunk);
            return original.call(context);
        }
        if (spot == null) return Optional.empty();
        isleweaver$stubSpot.set(spot);
        try {
            return original.call(context);
        } finally {
            isleweaver$stubSpot.remove();
        }
    }

    @ModifyReturnValue(method = "getGenerationHeight", at = @At("RETURN"))
    private static BlockPos isleweaver$stubAtSpot(BlockPos original) {
        int[] spot = isleweaver$stubSpot.get();
        return spot == null ? original : new BlockPos(spot[0], spot[1], spot[2]);
    }
}
