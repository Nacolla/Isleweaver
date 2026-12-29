package com.thebeyond.isleweaver.compat.phantasm;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class ThinIslandRules {
    private static final int DEPTH = 4;

    private ThinIslandRules() {}

    public static List<Pair<ResourceLocation, JsonObject>> fit(List<Pair<ResourceLocation, JsonObject>> rules) {
        return rules.stream().map(rule -> {
            if (!rule.getFirst().getNamespace().equals("phantasm")) return rule;
            JsonObject fitted = rule.getSecond().deepCopy();
            fit(fitted);
            return Pair.of(rule.getFirst(), fitted);
        }).toList();
    }

    private static void fit(JsonElement element) {
        if (element instanceof JsonArray array) {
            array.forEach(ThinIslandRules::fit);
        } else if (element instanceof JsonObject object) {
            if (object.get("invert") instanceof JsonObject depth && depth.has("offset") && depth.has("surface_type")
                    && depth.get("surface_type").getAsString().equals("floor") && depth.get("offset").getAsInt() > DEPTH) {
                depth.addProperty("offset", DEPTH);
            }
            object.asMap().values().forEach(ThinIslandRules::fit);
        }
    }
}
