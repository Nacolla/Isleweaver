package com.thebeyond.isleweaver.mixin.betterend;

import net.minecraft.world.level.chunk.CarvingMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.BitSet;

@Mixin(CarvingMask.class)
public interface CarvingMaskAccessor {
    @Accessor("mask")
    BitSet isleweaver$cells();

    @Invoker("getIndex")
    int isleweaver$index(int x, int y, int z);
}
