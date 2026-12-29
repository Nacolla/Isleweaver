package com.thebeyond.isleweaver.mixin.phantasm;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.util.Either;
import com.thebeyond.api.compat.PancakeScan;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import com.thebeyond.isleweaver.compat.phantasm.PhantasmProfiles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Comparator;
import java.util.Optional;

@Mixin(JigsawStructure.class)
public abstract class ShatteredTowerStartMixin {
    @Shadow @Final private HeightProvider startHeight;

    @WrapMethod(method = "findGenerationPoint")
    private Optional<Structure.GenerationStub> isleweaver$highestGroundOfTheChunk(Structure.GenerationContext context,
            Operation<Optional<Structure.GenerationStub>> original) {
        Optional<Structure.GenerationStub> start = original.call(context);
        Structure self = (Structure) (Object) this;
        if (start.isEmpty() || !LakeLayer.isBeyond(context.chunkGenerator()) || !PhantasmProfiles.SHATTERED_TOWER.equals(
                context.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(self))) return start;
        StructurePiecesBuilder pieces = start.get().getPiecesBuilder();
        int hover = this.startHeight.sample(context.random(),
                new WorldGenerationContext(context.chunkGenerator(), context.heightAccessor()));
        int from = pieces.getBoundingBox().minY();
        BlockPos at = start.get().position();
        if (from > context.heightAccessor().getMinBuildHeight() + hover && context.validBiome().test(
                context.biomeSource().getNoiseBiome(QuartPos.fromBlock(at.getX()), QuartPos.fromBlock(at.getY()),
                        QuartPos.fromBlock(at.getZ()), context.randomState().sampler()))) return start;
        return PancakeScan.orderedEndBiomeLayersInChunk(context.chunkGenerator(), context.chunkPos().x, context.chunkPos().z,
                        context.heightAccessor(), context.randomState(), self.biomes(), PancakeScan.LAYER_MIN_HEADROOM).stream()
                .max(Comparator.comparingInt(layer -> layer[1])).map(layer -> {
                    int highest = context.heightAccessor().getMaxBuildHeight() - 1 - PhantasmProfiles.SHATTERED_TOWER_RISE;
                    int to = Math.min(layer[1] + 1 + hover, highest);
                    pieces.build().pieces().forEach(piece -> piece.move(layer[0] - at.getX(), to - from, layer[2] - at.getZ()));
                    return new Structure.GenerationStub(new BlockPos(layer[0], layer[1] + 1, layer[2]), Either.right(pieces));
                });
    }
}
