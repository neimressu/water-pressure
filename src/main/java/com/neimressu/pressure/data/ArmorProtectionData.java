package com.neimressu.pressure.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.common.collect.ImmutableMap;
import com.neimressu.pressure.PressureMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.fml.common.Mod;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = PressureMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ArmorProtectionData extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String FOLDER = "pressure";

    private static final Map<String, Double> singleProtectionCache = new ConcurrentHashMap<>();
    private static final Map<Set<String>, Double> fullSetProtectionCache = new ConcurrentHashMap<>();
    private static final Map<String, PressureModifier> effectModifierCache = new ConcurrentHashMap<>();
    private static final Map<String, PressureModifier> enchantmentModifierCache = new ConcurrentHashMap<>();
    private static final Map<String, PressureModifier> enchantmentPerLevelModifierCache = new ConcurrentHashMap<>();


    public ArmorProtectionData() {
        super(GSON, FOLDER);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler) {
        singleProtectionCache.clear();
        fullSetProtectionCache.clear();
        effectModifierCache.clear();
        enchantmentModifierCache.clear();
        enchantmentPerLevelModifierCache.clear();

        PressureMod.LOGGER.info("Loading armor protection data from datapacks...");

        int loadedItems = 0;
        int loadedSets = 0;
        int loadedEffects = 0;
        int loadedEnchantments = 0;

        for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
            ResourceLocation location = entry.getKey();
            JsonElement element = entry.getValue();

            try {
                JsonObject root = element.getAsJsonObject();

                if (root.has("single_items")) {
                    JsonObject singleItems = root.getAsJsonObject("single_items");
                    for (Map.Entry<String, JsonElement> itemEntry : singleItems.entrySet()) {
                        String itemId = itemEntry.getKey();
                        double maxPressure = itemEntry.getValue().getAsDouble();
                        singleProtectionCache.put(itemId, maxPressure);
                        loadedItems++;
                        PressureMod.LOGGER.debug("Loaded single item: {} -> {}", itemId, maxPressure);
                    }
                }

                if (root.has("full_sets")) {
                    JsonObject fullSets = root.getAsJsonObject("full_sets");
                    for (Map.Entry<String, JsonElement> setEntry : fullSets.entrySet()) {
                        String setName = setEntry.getKey();
                        JsonObject setData = setEntry.getValue().getAsJsonObject();

                        if (setData.has("items") && setData.has("max_pressure") && setData.get("items").isJsonObject()) {
                            Set<String> armorSet = new HashSet<>();
                            JsonObject items = setData.getAsJsonObject("items");

                            // Проверяем наличие всех четырех частей брони
                            if (items.has("helmet") && items.has("chestplate") &&
                                    items.has("leggings") && items.has("boots")) {

                                armorSet.add(items.get("helmet").getAsString().trim());
                                armorSet.add(items.get("chestplate").getAsString().trim());
                                armorSet.add(items.get("leggings").getAsString().trim());
                                armorSet.add(items.get("boots").getAsString().trim());

                                double maxPressure = setData.get("max_pressure").getAsDouble();
                                fullSetProtectionCache.put(armorSet, maxPressure);
                                loadedSets++;
                                PressureMod.LOGGER.debug("Loaded full set '{}': {} -> {}",
                                        setName, armorSet, maxPressure);
                            } else {
                                PressureMod.LOGGER.warn("Full set '{}' is missing required items (helmet, chestplate, leggings, boots)", setName);
                            }
                        }
                    }
                }

                if (root.has("effects")) {
                    JsonObject effects = root.getAsJsonObject("effects");
                    for (Map.Entry<String, JsonElement> effectEntry : effects.entrySet()) {
                        String effectId = effectEntry.getKey();
                        if (effectEntry.getValue().isJsonObject()) {
                            JsonObject modData = effectEntry.getValue().getAsJsonObject();
                            double add = modData.has("add") ? modData.get("add").getAsDouble() : 0.0;
                            double multiply = modData.has("multiply") ? modData.get("multiply").getAsDouble() : 1.0;
                            effectModifierCache.put(effectId, new PressureModifier(add, multiply));
                            loadedEffects++;
                            PressureMod.LOGGER.debug("Loaded effect modifier: {} -> add: {}, multiply: {}", effectId, add, multiply);
                        }
                    }
                }

                if (root.has("enchantments")) {
                    JsonObject enchantments = root.getAsJsonObject("enchantments");
                    for (Map.Entry<String, JsonElement> enchEntry : enchantments.entrySet()) {
                        String enchId = enchEntry.getKey();
                        if (enchEntry.getValue().isJsonObject()) {
                            JsonObject modData = enchEntry.getValue().getAsJsonObject();
                            // Проверяем, зависит ли модификатор от уровня
                            if (modData.has("add_per_level") || modData.has("multiply_per_level")) {
                                double addPerLevel = modData.has("add_per_level") ? modData.get("add_per_level").getAsDouble() : 0.0;
                                double multiplyPerLevel = modData.has("multiply_per_level") ? modData.get("multiply_per_level").getAsDouble() : 1.0;
                                // Для умножения базовое значение должно быть 1, а не 0
                                if (modData.has("multiply_per_level")) multiplyPerLevel -= 1.0; // Храним только дельту

                                enchantmentPerLevelModifierCache.put(enchId, new PressureModifier(addPerLevel, multiplyPerLevel));
                                PressureMod.LOGGER.debug("Loaded enchantment per-level modifier: {} -> add_per_level: {}, multiply_per_level_delta: {}", enchId, addPerLevel, multiplyPerLevel);
                            } else {
                                double add = modData.has("add") ? modData.get("add").getAsDouble() : 0.0;
                                double multiply = modData.has("multiply") ? modData.get("multiply").getAsDouble() : 1.0;
                                enchantmentModifierCache.put(enchId, new PressureModifier(add, multiply));
                                PressureMod.LOGGER.debug("Loaded enchantment modifier: {} -> add: {}, multiply: {}", enchId, add, multiply);
                            }
                            loadedEnchantments++;
                        }
                    }
                }

            } catch (Exception e) {
                PressureMod.LOGGER.error("Failed to load armor data from {}: {}", location, e.getMessage());
            }
        }

        PressureMod.LOGGER.info("Loaded {} single items, {} full sets, {} effects, and {} enchantments from datapacks",
                loadedItems, loadedSets, loadedEffects, loadedEnchantments);
    }

    public static double getProtectionMaxPressure(String itemId) {
        return singleProtectionCache.getOrDefault(itemId, 0.0);
    }

    public static boolean hasSingleProtection(String itemId) {
        return singleProtectionCache.containsKey(itemId);
    }

    public static double getFullSetMaxPressure(Set<String> equippedArmor) {
        return fullSetProtectionCache.getOrDefault(equippedArmor, 0.0);
    }

    public static PressureModifier getEffectModifier(String effectId) {
        return effectModifierCache.get(effectId);
    }

    public static PressureModifier getEnchantmentModifier(String enchantmentId) {
        return enchantmentModifierCache.get(enchantmentId);
    }

    public static PressureModifier getEnchantmentPerLevelModifier(String enchantmentId) {
        return enchantmentPerLevelModifierCache.get(enchantmentId);
    }
    public static PressureModifier getEnchantmentModifierForLevel(String enchantmentId, int level) {
        PressureModifier perLevelMod = enchantmentPerLevelModifierCache.get(enchantmentId);
        if (perLevelMod != null) {
            double totalAdd = perLevelMod.getAdd() * level;
            // (1 + delta * level)
            double totalMultiply = 1.0 + (perLevelMod.getMultiply() * level);
            return new PressureModifier(totalAdd, totalMultiply);
        }
        return enchantmentModifierCache.get(enchantmentId); // Возвращаем фиксированный модификатор, если есть
    }

    public static Map<String, Double> getAllSingleProtections() {
        return ImmutableMap.copyOf(singleProtectionCache);
    }

    public static void reload() {
        PressureMod.LOGGER.info("Armor protection data reload requested (will reload on next resource pack reload)");
    }
}