package com.neimressu.pressure.data;

import com.google.gson.JsonObject;
import com.neimressu.pressure.PressureMod;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import java.util.concurrent.CompletableFuture;

public class PressureDataGen implements DataProvider {
    private final PackOutput.PathProvider pathProvider;

    public PressureDataGen(PackOutput output) {
        this.pathProvider = output.createPathProvider(PackOutput.Target.DATA_PACK, "pressure");
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        JsonObject root = new JsonObject();

        JsonObject singleItems = new JsonObject();
        singleItems.addProperty("minecraft:turtle_helmet", 3.0);
        root.add("single_items", singleItems);

        JsonObject fullSets = new JsonObject();
        root.add("full_sets", fullSets);

        JsonObject effects = new JsonObject();
        JsonObject waterBreathing = new JsonObject();
        waterBreathing.addProperty("add", 5.0); // Добавляет 5 единиц к макс. давлению
        waterBreathing.addProperty("multiply", 1.1); // Увеличивает итоговое давление на 10%
        effects.add("minecraft:water_breathing", waterBreathing);

        JsonObject fatigue = new JsonObject();
        fatigue.addProperty("add", -2.0); // Уменьшает на 2 единицы
        effects.add("minecraft:fatigue", fatigue);
        root.add("effects", effects);

        JsonObject enchantments = new JsonObject();
        JsonObject respiration = new JsonObject();
        respiration.addProperty("add_per_level", 2.0);
        enchantments.add("minecraft:respiration", respiration);

        JsonObject depthStrider = new JsonObject();
        depthStrider.addProperty("multiply_per_level", 1.05); // +5% за каждый уровень
        enchantments.add("minecraft:depth_strider", depthStrider);
        root.add("enchantments", enchantments);

        ResourceLocation location = new ResourceLocation(PressureMod.MOD_ID, "armor_protection");
        return DataProvider.saveStable(cache, root, pathProvider.json(location));
    }

    @Override
    public String getName() {
        return "Pressure Armor Protection Data";
    }
}