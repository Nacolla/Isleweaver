package com.thebeyond.isleweaver.mixin.formations;

import com.thebeyond.isleweaver.compat.formations.CeilingAnchorGate;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Pseudo
@Mixin(targets = "com.supermartijn642.formations.structure.PiecedStructure", remap = false)
public abstract class PiecedStructureCeilingMixin {
    @Inject(method = "findGenerationPoint(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;)Ljava/util/Optional;",
            at = @At("HEAD"))
    private void isleweaver$armCeilingGate(Structure.GenerationContext context,
                                           CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        CeilingAnchorGate.arm(context);
    }

    @Inject(method = "findGenerationPoint(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;)Ljava/util/Optional;",
            at = @At("RETURN"), cancellable = true)
    private void isleweaver$settleCeilingAnchor(Structure.GenerationContext context,
                                                CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        Optional<Structure.GenerationStub> found = cir.getReturnValue();
        Optional<Structure.GenerationStub> settled = CeilingAnchorGate.settle((Structure) (Object) this, context, found);
        if (settled != found) cir.setReturnValue(settled);
    }
}
