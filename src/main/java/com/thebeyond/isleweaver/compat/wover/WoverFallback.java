package com.thebeyond.isleweaver.compat.wover;

import com.thebeyond.isleweaver.Isleweaver;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;

// WorldWeaver wraps the End source but still asks the wrapped one at every position, so soup mode works on the wrapped one
public final class WoverFallback {
    private static final String WOVER_SOURCE = "org.betterx.wover.generator.api.biomesource.WoverBiomeSource";
    private static volatile boolean warned;

    private WoverFallback() {}

    public static BiomeSource unwrap(BiomeSource source) {
        for (Class<?> c = source.getClass(); c != null; c = c.getSuperclass()) {
            if (!c.getName().equals(WOVER_SOURCE)) continue;
            try {
                Field field = c.getDeclaredField("fallbackBiomeSource");
                field.setAccessible(true);
                if (field.get(source) instanceof BiomeSource fallback && fallback != source) return fallback;
            } catch (Throwable t) {
                if (!warned) {
                    warned = true;
                    Isleweaver.LOGGER.warn("[Isleweaver] Could not read WorldWeaver's End fallback source: {}", t.toString());
                }
            }
            return source;
        }
        return source;
    }

    public static Set<Holder<Biome>> possibleBiomes(BiomeSource source) {
        BiomeSource inner = unwrap(source);
        if (inner == source) return source.possibleBiomes();
        Set<Holder<Biome>> all = new HashSet<>(source.possibleBiomes());
        all.addAll(inner.possibleBiomes());
        return all;
    }
}
