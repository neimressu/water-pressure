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
import java.util.Set;
import java.util.HashSet;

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
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> singleProtectionItems;
        public final ForgeConfigSpec.ConfigValue<List<? extends List<? extends String>>> fullSetProtections;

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
                    .defineInRange("pressureIncreaseRate", 0.05, 0.001, 1.0);

            pressureDecreaseRate = builder
                    .comment("How fast pressure decreases when going shallower (per tick)")
                    .defineInRange("pressureDecreaseRate", 0.03, 0.001, 1.0);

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

            singleProtectionItems = builder
                    .comment(
                            "Items that alone provide full pressure protection (single item is enough).",
                            "Format: \"minecraft:item_name\"",
                            "Examples: \"minecraft:turtle_helmet\", \"minecraft:iron_helmet\""
                    )
                    .defineList("singleProtectionItems",
                            List.of(),
                            obj -> obj instanceof String && ((String)obj).contains(":"));

            fullSetProtections = builder
                    .comment(
                            "Full armor sets that provide pressure protection when ALL pieces are worn.",
                            "Each set is a list of exactly 4 items (helmet, chestplate, leggings, boots).",
                            "If any piece is missing or different, protection is NOT granted.",
                            "Format: [\"minecraft:item_helmet\", \"minecraft:item_chestplate\", \"minecraft:item_leggings\", \"minecraft:item_boots\"]"
                    )
                    .defineList("fullSetProtections",
                            List.of(
                            ),
                            obj -> {
                                if (!(obj instanceof List)) return false;
                                List<?> list = (List<?>) obj;
                                if (list.size() != 4) return false;
                                for (Object item : list) {
                                    if (!(item instanceof String) || !((String)item).contains(":")) return false;
                                }
                                return true;
                            });

            builder.pop();
        }
    }

    public static final ServerConfig SERVER_CONFIG;
    private static final ForgeConfigSpec serverSpec;

    private static Set<String> cachedSingleItems = null;
    private static List<Set<String>> cachedFullSets = null;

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
        cachedSingleItems = null;
        cachedFullSets = null;
    }

    public static Set<String> getSingleProtectionItems() {
        if (cachedSingleItems == null) {
            cachedSingleItems = new HashSet<>();
            List<? extends String> items = SERVER_CONFIG.singleProtectionItems.get();
            if (items != null) {
                cachedSingleItems.addAll(items);
            }
        }
        return cachedSingleItems;
    }

    public static List<Set<String>> getFullSetProtections() {
        if (cachedFullSets == null) {
            cachedFullSets = new ArrayList<>();
            List<? extends List<? extends String>> sets = SERVER_CONFIG.fullSetProtections.get();
            if (sets != null) {
                for (List<? extends String> set : sets) {
                    if (set.size() == 4) {
                        cachedFullSets.add(new HashSet<>(set));
                    }
                }
            }
        }
        return cachedFullSets;
    }

    public static boolean isItemProtected(String itemId) {
        return getSingleProtectionItems().contains(itemId);
    }
}