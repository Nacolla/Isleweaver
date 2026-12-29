package com.thebeyond.isleweaver.compat.phantasm;

import com.mojang.datafixers.util.Pair;
import com.thebeyond.isleweaver.Isleweaver;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class PhantasmBiomeConfigFilter {

    private static final String END_DATA = "net.lyof.phantasm.world.biome.EndDataCompat";

    private PhantasmBiomeConfigFilter() {}

    public static List<ResourceKey<Biome>> disabledAmong(Collection<ResourceKey<Biome>> candidates) {
        try {
            Class<?> data = Class.forName(END_DATA);
            Method managed = data.getMethod("contains", ResourceLocation.class);
            Set<Object> on = new HashSet<>();
            for (String list : List.of("getEnabledWeightedBiomes", "getNoiseBiomes")) {
                for (Object entry : (List<?>) data.getMethod(list).invoke(null)) on.add(((Pair<?, ?>) entry).getFirst());
            }
            List<ResourceKey<Biome>> off = new ArrayList<>();
            for (ResourceKey<Biome> key : candidates) {
                if (!on.contains(key.location()) && (boolean) managed.invoke(null, key.location())) off.add(key);
            }
            return off;
        } catch (ClassNotFoundException notPresent) {
            return List.of();
        } catch (Throwable t) {
            Isleweaver.LOGGER.debug("[Isleweaver] Phantasm biome weights not read (non-fatal): {}", t.toString());
            return List.of();
        }
    }
}
