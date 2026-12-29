package com.thebeyond.isleweaver.mixin.phantasm;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import com.thebeyond.isleweaver.compat.phantasm.RuinHouses;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.OceanRuinStructure;
import org.spongepowered.asm.mixin.Mixin;

import java.util.Optional;

@Mixin(OceanRuinStructure.class)
public abstract class EndRuinStructureMixin {

    @WrapMethod(method = "findGenerationPoint")
    private Optional<Structure.GenerationStub> isleweaver$onAnIslandOfTheChunk(Structure.GenerationContext context,
            Operation<Optional<Structure.GenerationStub>> original) {
        Optional<Structure.GenerationStub> start = original.call(context);
        Structure self = (Structure) (Object) this;
        if (start.isEmpty() || !LakeLayer.isBeyond(context.chunkGenerator())
                || !RuinHouses.END_RUIN.equals(BuiltInRegistries.STRUCTURE_TYPE.getKey(self.type()))) return start;
        return RuinHouses.settle(context, self.biomes(), start.get().getPiecesBuilder());
    }
}
