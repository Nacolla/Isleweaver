package com.thebeyond.isleweaver.mixin.betterend;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.thebeyond.isleweaver.compat.betterend.LakeLayer;
import com.thebeyond.isleweaver.compat.betterend.LayerAnchor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

// these features re-read the surface through the heightmap, so without the anchor every copy lands on the column's top layer
@Pseudo
@Mixin(targets = {
        "org.betterx.betterend.world.features.terrain.SurfaceVentFeature",
        "org.betterx.betterend.world.features.terrain.GeyserFeature",
        "org.betterx.betterend.world.features.terrain.SulphuricLakeFeature",
        "org.betterx.betterend.world.features.terrain.FallenPillarFeature",
        "org.betterx.betterend.world.features.terrain.ObsidianBoulderFeature",
        "org.betterx.betterend.world.features.terrain.ObsidianPillarBasementFeature",
        "org.betterx.betterend.world.features.terrain.DesertLakeFeature",
        "org.betterx.betterend.world.features.terrain.PondWithWaterfallFeature",
        "org.betterx.betterend.world.features.bushes.AmaranitaPatchFeature"}, remap = false)
public abstract class LayerAnchoredFeatureMixin {
    @WrapMethod(method = "place(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z")
    private boolean isleweaver$anchorToPlacedLayer(FeaturePlaceContext<?> context, Operation<Boolean> original) {
        if (!LakeLayer.isBeyond(context.level())) return original.call(context);
        Integer previous = LayerAnchor.enter(context.origin().getY());
        try {
            return original.call(context);
        } finally {
            LayerAnchor.exit(previous);
        }
    }

    // the pond calls getHeight itself instead of DefaultFeature's surface helpers
    @WrapOperation(method = {"place", "probeFlatPlateau"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/WorldGenLevel;getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I"))
    private int isleweaver$layerHeight(WorldGenLevel level, Heightmap.Types type, int x, int z, Operation<Integer> op) {
        if (!LayerAnchor.active()) return op.call(level, type, x, z);
        return LayerAnchor.surfaceY(level, x, z, level.getMinBuildHeight());
    }
}
