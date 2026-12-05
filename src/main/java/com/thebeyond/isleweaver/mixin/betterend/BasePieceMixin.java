package com.thebeyond.isleweaver.mixin.betterend;

import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.betterx.betterend.world.structures.piece.BasePiece", remap = false)
public abstract class BasePieceMixin {
    @Inject(method = "setChunkBlock", at = @At("HEAD"), cancellable = true)
    private static void isleweaver$keepLakeOnItsLayer(ChunkAccess chunk, BlockPos pos, BlockState state, CallbackInfo ci) {
        if (!LakeLayer.allowWrite(chunk, pos, state)) ci.cancel();
    }
}
