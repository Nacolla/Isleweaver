package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thebeyond.isleweaver.compat.betterend.BetterEndYGate;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import com.thebeyond.api.compat.PancakeScan;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// ordinal=0 deliberately hits only the y > 50 floor, the randRange(50,100) bound must stay as is
@Pseudo
@Mixin(targets = "org.betterx.betterend.world.structures.features.PaintedMountainStructure", remap = false)
public abstract class PaintedMountainStructureMixin {
    @ModifyExpressionValue(method = "generatePieces", at = @At(value = "CONSTANT", args = "intValue=50", ordinal = 0))
    private int isleweaver$relativizeYFloor(int original) {
        return BetterEndYGate.dimRelative(original);
    }

    @WrapOperation(
        method = "generatePieces",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getBaseHeight(IILnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)I")
    )
    private int isleweaver$readSpotYForPlacement(
            ChunkGenerator gen, int x, int z, Heightmap.Types type,
            LevelHeightAccessor level, RandomState random, Operation<Integer> op) {
        int[] spot = isleweaver$ownSpot(gen, x, z, level, random);
        return spot != null ? spot[1] : op.call(gen, x, z, type, level, random);
    }

    @Redirect(
        method = "generatePieces",
        at = @At(value = "NEW", target = "(III)Lnet/minecraft/core/BlockPos;")
    )
    private BlockPos isleweaver$alignPieceCenter(int x, int y, int z,
            StructurePiecesBuilder builder, Structure.GenerationContext context) {
        int[] spot = isleweaver$ownSpot(context.chunkGenerator(), x, z, context.heightAccessor(), context.randomState());
        return spot != null ? new BlockPos(spot[0], y, spot[2]) : new BlockPos(x, y, z);
    }

    // the shared spot of a chunk belongs to whichever structure looked at it first, so the mountain asks with its own biomes
    @Unique
    private int[] isleweaver$ownSpot(ChunkGenerator gen, int x, int z, LevelHeightAccessor level, RandomState random) {
        if (!LakeLayer.isBeyond(gen)) return null;
        return PancakeScan.pickEndBiomeSpotInChunk(gen, x >> 4, z >> 4, level, random, ((Structure) (Object) this).biomes());
    }
}
