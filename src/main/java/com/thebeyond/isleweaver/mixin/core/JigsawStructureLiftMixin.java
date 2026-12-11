package com.thebeyond.isleweaver.mixin.core;

import com.thebeyond.isleweaver.compat.BuriedFloaterLift;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(JigsawStructure.class)
public abstract class JigsawStructureLiftMixin {

    @Inject(method = "findGenerationPoint", at = @At("RETURN"), cancellable = true)
    private void isleweaver$liftBuriedFloater(Structure.GenerationContext context,
                                              CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        Optional<Structure.GenerationStub> found = cir.getReturnValue();
        Optional<Structure.GenerationStub> lifted = BuriedFloaterLift.settle((Structure) (Object) this, context, found);
        if (lifted != found) cir.setReturnValue(lifted);
    }
}
