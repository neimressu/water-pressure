package com.neimressu.pressure.config;

import com.neimressu.pressure.PressureMod;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

public class PressureConfig {
    public static final GameRules.Key<GameRules.IntegerValue> PRESSURE_DAMAGE_ENABLED =
            GameRules.register("pressureDamageEnabled", GameRules.Category.PLAYER, GameRules.IntegerValue.create(1));
    public static final GameRules.Key<GameRules.BooleanValue> PRESSURE_DEBUG =
            GameRules.register("pressureDebug", GameRules.Category.PLAYER, GameRules.BooleanValue.create(false));

    public static class ServerConfig {
        public final ForgeConfigSpec.IntValue basePressureStartDepth;
        public final ForgeConfigSpec.DoubleValue pressureMultiplier;
        public final ForgeConfigSpec.DoubleValue pressureIncreaseRate;
        public final ForgeConfigSpec.DoubleValue pressureDecreaseRate;
        public final ForgeConfigSpec.DoubleValue baseDamagePerSecond;
        public final ForgeConfigSpec.DoubleValue damageThreshold;
        public final ForgeConfigSpec.DoubleValue instantDeathPressureThreshold;
        // public final ForgeConfigSpec.ConfigValue<List<? extends String>> singleProtectionItems;
        // public final ForgeConfigSpec.ConfigValue<List<? extends String>> fullSetProtections;

        ServerConfig(ForgeConfigSpec.Builder builder) {
            builder.comment("Pressure Mod Configuration").push("pressure");

            basePressureStartDepth = builder
                    .comment("Depth (in blocks) where pressure starts applying")
                    .defineInRange("basePressureStartDepth", 10, 1, 1024);

            pressureMultiplier = builder
                    .comment("How much pressure increases per block below start depth")
                    .defineInRange("pressureMultiplier", 0.02, 0.001, 10.0);

            pressureIncreaseRate = builder
                    .comment("How fast pressure increases when going deeper (per tick)")
                    .defineInRange("pressureIncreaseRate", 0.05, 0.001, 10.0);

            pressureDecreaseRate = builder
                    .comment("How fast pressure decreases when going shallower (per tick)")
                    .defineInRange("pressureDecreaseRate", 0.03, 0.001, 10.0);

            baseDamagePerSecond = builder
                    .comment("Base damage per second at pressure level 1.0 (1 heart = 2 damage)")
                    .defineInRange("baseDamagePerSecond", 2.0, 0.5, 100.0);

            damageThreshold = builder
                    .comment("Pressure threshold at which players start taking damage (pressure below this value causes no damage)")
                    .defineInRange("damageThreshold", 1.0, 0.0, 100.0);

            instantDeathPressureThreshold = builder
                    .comment("Pressure level at which player instantly dies (set to -1 to disable this feature)")
                    .comment("Example: 5.0 means player dies immediately when pressure reaches 5.0 or higher")
                    .defineInRange("instantDeathPressureThreshold", -1.0, -1.0, 1000.0);

            builder.pop();

            builder.comment("Armor Protection Configuration").push("protection");
            /*
            singleProtectionItems = builder
                    .comment(
                            "Items that provide pressure protection with a maximum pressure limit.",
                            "Format: \"minecraft:item_name:maxPressure\"",
                            "Examples:",
                            "  \"minecraft:turtle_helmet:3.0\" - Protects up to pressure 3.0",
                            "  \"minecraft:iron_helmet:2.0\" - Protects up to pressure 2.0",
                            "  \"minecraft:netherite_chestplate:100.0\" - Protects up to pressure 100.0",
                            "If pressure exceeds maxPressure, protection is bypassed and player takes damage."
                    )
                    .defineList("singleProtectionItems",
                            List.of(),
                            obj -> obj instanceof String && ((String)obj).split(":").length >= 3);

            fullSetProtections = builder
                    .comment(
                            "Full armor sets that provide pressure protection with a maximum pressure limit.",
                            "Format: \"helmet,chestplate,leggings,boots|protectionValue\"",
                            "Examples:",
                            "  \"minecraft:diamond_helmet,minecraft:diamond_chestplate,minecraft:diamond_leggings,minecraft:diamond_boots|5.0\"",
                            "  \"minecraft:netherite_helmet,minecraft:netherite_chestplate,minecraft:netherite_leggings,minecraft:netherite_boots|40.0\"",
                            "All 4 pieces must be worn for protection to apply.",
                            "If pressure exceeds maxPressure, protection is bypassed and player takes damage."
                    )
                    .defineList("fullSetProtections",
                            List.of(),
                            obj -> {
                                if (!(obj instanceof String str)) {
                                    return false;
                                }
                                String[] parts = str.split("\\|");
                                if (parts.length != 2) {
                                    PressureMod.LOGGER.debug("Wrong format (should be 'items|value'): {}", str);
                                    return false;
                                }
                                String[] items = parts[0].split(",");
                                if (items.length != 4) {
                                    PressureMod.LOGGER.debug("Should have exactly 4 items: {}", str);
                                    return false;
                                }
                                for (String item : items) {
                                    if (!item.contains(":")) {
                                        PressureMod.LOGGER.debug("Invalid item format: {}", item);
                                        return false;
                                    }
                                }
                                try {
                                    Double.parseDouble(parts[1]);
                                    return true;
                                } catch (NumberFormatException e) {
                                    PressureMod.LOGGER.debug("Invalid number: {}", parts[1]);
                                    return false;
                                }
                            });
            */
            builder.pop();
        }
    }

    public static final ServerConfig SERVER_CONFIG;
    private static final ForgeConfigSpec serverSpec;

    private static Map<String, Double> cachedSingleProtection = null;
    private static Map<List<String>, Double> cachedFullSetProtection = null;

    static {
        final Pair<ServerConfig, ForgeConfigSpec> specPair = new ForgeConfigSpec.Builder().configure(ServerConfig::new);
        serverSpec = specPair.getRight();
        SERVER_CONFIG = specPair.getLeft();
    }

    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, serverSpec);
    }

    @SubscribeEvent
    public static void onLoad(ModConfigEvent event) {
        clearCache();
        PressureMod.LOGGER.info("Pressure config reloaded!");
    }

    public static void clearCache() {
        cachedSingleProtection = null;
        cachedFullSetProtection = null;
    }
    /*
    public static Map<String, Double> getSingleProtection() {
        if (cachedSingleProtection == null) {
            cachedSingleProtection = new HashMap<>();
            List<? extends String> items = SERVER_CONFIG.singleProtectionItems.get();
            if (items != null) {
                for (String item : items) {
                    String[] parts = item.split(":");
                    if (parts.length >= 3) {
                        String itemId = parts[0] + ":" + parts[1];
                        try {
                            double maxPressure = Double.parseDouble(parts[2]);
                            cachedSingleProtection.put(itemId, maxPressure);
                        } catch (NumberFormatException e) {
                            PressureMod.LOGGER.warn("Invalid max pressure format for item: {}, error: {}", item, e.getMessage());
                        }
                    }
                }
            }
        }
        return cachedSingleProtection;
    }

    public static Map<List<String>, Double> getFullSetProtection() {
        if (cachedFullSetProtection == null) {
            cachedFullSetProtection = new HashMap<>();
            List<? extends String> sets = SERVER_CONFIG.fullSetProtections.get();

            if (sets != null && !sets.isEmpty()) {
                PressureMod.LOGGER.info("Loading {} full armor sets from config", sets.size());

                for (String entry : sets) {
                    try {
                        String[] parts = entry.split("\\|");
                        if (parts.length == 2) {
                            String[] items = parts[0].split(",");
                            if (items.length == 4) {
                                List<String> armorSet = new ArrayList<>();
                                armorSet.add(items[0]); // helmet
                                armorSet.add(items[1]); // chestplate
                                armorSet.add(items[2]); // leggings
                                armorSet.add(items[3]); // boots

                                double maxPressure = Double.parseDouble(parts[1]);
                                cachedFullSetProtection.put(armorSet, maxPressure);
                                PressureMod.LOGGER.info("✓ Loaded full set: {} -> {}", armorSet, maxPressure);
                            }
                        }
                    } catch (Exception e) {
                        PressureMod.LOGGER.error("Failed to parse full armor set: {}", entry, e);
                    }
                }
            } else {
                PressureMod.LOGGER.info("No full armor sets configured");
            }
        }
        return cachedFullSetProtection;
    }

    public static double getProtectionMaxPressure(String itemId) {
        return getSingleProtection().getOrDefault(itemId, 0.0);
    }

    public static boolean hasSingleProtection(String itemId) {
        return getSingleProtection().containsKey(itemId);
    }

    public static double getFullSetMaxPressure(List<String> armorSet) {
        for (Map.Entry<List<String>, Double> entry : getFullSetProtection().entrySet()) {
            if (entry.getKey().equals(armorSet)) {
                return entry.getValue();
            }
        }
        return 0.0;
    }
    */
}