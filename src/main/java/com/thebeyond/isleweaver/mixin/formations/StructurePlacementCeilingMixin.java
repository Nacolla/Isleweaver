package com.thebeyond.isleweaver.mixin.formations;

import com.thebeyond.isleweaver.compat.formations.CeilingAnchorGate;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Pseudo
@Mixin(targets = "com.supermartijn642.formations.structure.StructurePlacement", remap = false)
public abstract class StructurePlacementCeilingMixin {
    @Inject(method = "findHeight(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;"
            + "Lnet/minecraft/world/level/levelgen/structure/BoundingBox;)Ljava/util/Optional;", at = @At("HEAD"), cancellable = true)
    private void isleweaver$beyondCeiling(Structure.GenerationContext context, BoundingBox box,
                                          CallbackInfoReturnable<Optional<Integer>> cir) {
        if ("CEILING".equals(((Enum<?>) (Object) this).name()) && CeilingAnchorGate.handles(context)) {
            cir.setReturnValue(CeilingAnchorGate.firstHeight(context, box));
        }
    }
}
