package com.thebeyond.isleweaver.mixin.phantasm;

import com.thebeyond.isleweaver.compat.phantasm.RuinHouses;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.structures.OceanRuinPieces;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OceanRuinPieces.OceanRuinPiece.class)
public abstract class EndRuinPieceMixin extends TemplateStructurePiece {

    private EndRuinPieceMixin(StructurePieceType type, CompoundTag tag) {
        super(type, tag, null, null);
    }

    @Inject(method = "postProcess", at = @At("HEAD"), cancellable = true)
    private void isleweaver$keepItsIsland(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos, CallbackInfo ci) {
        if (this.getGenDepth() != RuinHouses.SETTLED) return;
        super.postProcess(level, structureManager, generator, random, box, chunkPos, pos);
        ci.cancel();
    }
}
