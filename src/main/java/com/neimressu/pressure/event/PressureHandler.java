package com.neimressu.pressure.event;

import com.neimressu.pressure.config.PressureConfig;
import com.neimressu.pressure.PressureMod;
import com.neimressu.pressure.data.PressureModifier;
import com.neimressu.pressure.data.ArmorProtectionData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

public class PressureHandler {
    private final Map<UUID, Double> currentPressureValue = new HashMap<>();
    private final Map<UUID, Double> pressureDamageAccumulator = new HashMap<>();
    private final Map<UUID, Integer> debugCooldown = new HashMap<>();

    @SubscribeEvent
    public void onPlayerTick(TickEvent.@NotNull PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (event.player.level().isClientSide) return;

        Player player = event.player;
        UUID playerId = player.getUUID();

        if (player.isDeadOrDying() || player.isCreative() || player.isSpectator()) {
            if (currentPressureValue.containsKey(playerId) || pressureDamageAccumulator.containsKey(playerId)) {
                currentPressureValue.remove(playerId);
                pressureDamageAccumulator.remove(playerId);
                debugCooldown.remove(playerId);
            }
            return;
        }

        int enabledValue = player.level().getGameRules().getInt(PressureConfig.PRESSURE_DAMAGE_ENABLED);
        if (enabledValue == -1) {
            currentPressureValue.remove(playerId);
            pressureDamageAccumulator.remove(playerId);
            return;
        }

        double depth = getDepthUnderWater(player);
        double startDepth = PressureConfig.SERVER_CONFIG.basePressureStartDepth.get();
        double pressureDecreaseRate = PressureConfig.SERVER_CONFIG.pressureDecreaseRate.get();

        boolean isInWater = isPlayerInWater(player);

        double targetPressure = 0;
        if (isInWater && depth > startDepth) {
            targetPressure = (depth - startDepth) * PressureConfig.SERVER_CONFIG.pressureMultiplier.get();
        }

        double currentPressure = currentPressureValue.getOrDefault(playerId, 0.0);
        double newPressure;

        if (targetPressure < currentPressure) {
            newPressure = Math.max(targetPressure, currentPressure - pressureDecreaseRate);
        } else if (targetPressure > currentPressure) {
            newPressure = Math.min(targetPressure, currentPressure + PressureConfig.SERVER_CONFIG.pressureIncreaseRate.get());
        } else {
            newPressure = currentPressure;
        }

        currentPressureValue.put(playerId, newPressure);

        double pressureValue = newPressure;
        double damageThreshold = PressureConfig.SERVER_CONFIG.damageThreshold.get();
        double instantDeathThreshold = PressureConfig.SERVER_CONFIG.instantDeathPressureThreshold.get();

        if (instantDeathThreshold > 0 && pressureValue >= instantDeathThreshold && isInWater) {
            player.hurt(player.damageSources().drown(), Float.MAX_VALUE);
            return;
        }

        boolean debugMode = player.level().getGameRules().getBoolean(PressureConfig.PRESSURE_DEBUG);
        if (debugMode) {
            int cooldown = debugCooldown.getOrDefault(playerId, 0);
            if (cooldown <= 0) {
                String depthStr = String.format("%.1f", depth);
                String pressureStr = String.format("%.2f", pressureValue);
                String targetPressureStr = String.format("%.2f", targetPressure);
                String status;

                if (!isInWater) {
                    status = "§aOn land";
                } else if (hasPressureProtection(player)) {
                    status = "§aProtected by armor";
                } else if (pressureValue <= damageThreshold) {
                    status = String.format("§aBelow threshold (%.1f/%.1f)", pressureValue, damageThreshold);
                } else {
                    double damageAccum = pressureDamageAccumulator.getOrDefault(playerId, 0.0);
                    status = String.format("§cPressure: %.1f | Damage: %.1f❤", pressureValue, damageAccum);
                }

                String instantDeathInfo = "";
                if (instantDeathThreshold > 0) {
                    if (pressureValue >= instantDeathThreshold && !hasPressureProtection(player)) {
                        instantDeathInfo = " §c§l| INSTANT DEATH ZONE!";
                    } else if (pressureValue >= instantDeathThreshold && hasPressureProtection(player)) {
                        instantDeathInfo = " §6| Would die instantly without armor!";
                    } else {
                        instantDeathInfo = String.format(" §7| Instant death at: %.1f", instantDeathThreshold);
                    }
                } else {
                    instantDeathInfo = " §7| Instant death: disabled";
                }

                player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal(
                                String.format("§7[Debug] §bDepth: §f%s §7blocks | §bPressure: §f%s §7(→%s) §7| %s | §7Threshold: §f%s%s",
                                        depthStr, pressureStr, targetPressureStr, status, damageThreshold, instantDeathInfo)), true);
                debugCooldown.put(playerId, 20);
            } else {
                debugCooldown.put(playerId, cooldown - 1);
            }
        } else {
            debugCooldown.remove(playerId);
        }

        if (!isInWater) {
            if (currentPressureValue.containsKey(playerId)) {
                currentPressureValue.put(playerId, Math.max(0, currentPressureValue.get(playerId) - pressureDecreaseRate * 2));
                if (currentPressureValue.get(playerId) <= 0.01) {
                    currentPressureValue.remove(playerId);
                    pressureDamageAccumulator.remove(playerId);
                }
            }
            return;
        }

        if (player.tickCount % 10 == 0 && pressureValue > 0.01 && !player.level().getGameRules().getBoolean(PressureConfig.PRESSURE_DEBUG)) {
            float progress = (float) (pressureValue / damageThreshold);
            String color = progress > 0.8f ? "§e" : "§a";

            if (instantDeathThreshold > 0 && pressureValue >= instantDeathThreshold * 0.8) {
                color = "§6§l";
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal(
                                color + String.format("CRITICAL PRESSURE: %.1f (Death at %.1f)!", pressureValue, instantDeathThreshold)), true);
            } else {
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal(
                                color + String.format("Pressure: %.1f", pressureValue)), true);
            }
        }

        if (pressureValue <= damageThreshold) {
            pressureDamageAccumulator.remove(playerId);
            return;
        }
        double protectionMaxPressure = getProtectionMaxPressure(player);

        if (protectionMaxPressure > 0) {
            if (pressureValue <= protectionMaxPressure) {
                if (pressureDamageAccumulator.containsKey(playerId)) {
                    pressureDamageAccumulator.remove(playerId);
                    if (debugMode) {
                        player.displayClientMessage(
                                net.minecraft.network.chat.Component.literal(
                                        String.format("§aPressure %.2f/%.2f - Protected by armor!", pressureValue, protectionMaxPressure)), true);
                    }
                }
                return;
            } else if (debugMode) {
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal(
                                String.format("§cPressure %.2f exceeds armor limit %.2f! Taking damage...", pressureValue, protectionMaxPressure)), true);
            }
        }

        double effectivePressure = pressureValue - damageThreshold;
        double damagePerSecond = PressureConfig.SERVER_CONFIG.baseDamagePerSecond.get() * effectivePressure;
        double damagePerTick = damagePerSecond / 20.0;

        double currentDamage = pressureDamageAccumulator.getOrDefault(playerId, 0.0);
        currentDamage += damagePerTick;

        if (currentDamage >= 1.0) {
            int damageToApply = (int) currentDamage;
            player.hurt(player.damageSources().drown(), damageToApply);
            currentDamage -= damageToApply;

            if (debugMode) {
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal(
                                String.format("§cTook §f%d §cdamage from pressure! (Effective: %.1f)",
                                        damageToApply, effectivePressure)), true);
            }
        }

        pressureDamageAccumulator.put(playerId, currentDamage);
    }

    @SubscribeEvent
    public void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player) {
            UUID playerId = player.getUUID();
            currentPressureValue.remove(playerId);
            pressureDamageAccumulator.remove(playerId);
            debugCooldown.remove(playerId);
        }
    }


    private double getProtectionMaxPressure(Player player) {
        double basePressure = 0.0;
        AtomicReference<Double> totalAdditive = new AtomicReference<>(0.0);
        AtomicReference<Double> totalMultiplier = new AtomicReference<>(1.0);

        Set<String> equippedArmorIds = new HashSet<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ARMOR) {
                ItemStack stack = player.getItemBySlot(slot);
                if (!stack.isEmpty()) {
                    String itemId = getItemId(stack);
                    equippedArmorIds.add(itemId);
                    basePressure = Math.max(basePressure, ArmorProtectionData.getProtectionMaxPressure(itemId));
                }
            }
        }

        if (equippedArmorIds.size() == 4) {
            double setPressure = ArmorProtectionData.getFullSetMaxPressure(equippedArmorIds);
            if (setPressure > 0) {
                basePressure = setPressure;
                PressureMod.LOGGER.debug("Full set protection matched: {} -> {}", equippedArmorIds, setPressure);
            }
        }

        player.getActiveEffects().forEach(effectInstance -> {
            ResourceLocation effectId = ForgeRegistries.MOB_EFFECTS.getKey(effectInstance.getEffect());
            if (effectId != null) {
                PressureModifier modifier = ArmorProtectionData.getEffectModifier(effectId.toString());
                if (modifier != null) {
                    totalAdditive.updateAndGet(v -> new Double((double) (v + modifier.getAdd())));
                    totalMultiplier.updateAndGet(v -> new Double((double) (v * modifier.getMultiply())));
                }
            }
        });

        player.getArmorSlots().forEach(itemStack -> {
            EnchantmentHelper.getEnchantments(itemStack).forEach((enchantment, level) -> {
                ResourceLocation enchId = ForgeRegistries.ENCHANTMENTS.getKey(enchantment);
                if (enchId != null) {
                    PressureModifier modifier = ArmorProtectionData.getEnchantmentModifierForLevel(enchId.toString(), level);
                    if (modifier != null) {
                        totalAdditive.updateAndGet(v -> new Double((double) (v + modifier.getAdd())));
                        totalMultiplier.updateAndGet(v -> new Double((double) (v * modifier.getMultiply())));
                    }
                }
            });
        });
        double finalPressure = (basePressure + totalAdditive.get()) * totalMultiplier.get();

        return finalPressure;
    }

    private boolean hasPressureProtection(Player player) {
        return getProtectionMaxPressure(player) > 0;
    }

    private @NotNull String getItemId(@NotNull ItemStack stack) {
        if (stack.isEmpty()) return "";
        return ForgeRegistries.ITEMS.getKey(stack.getItem()).toString();
    }

    private boolean isPlayerInWater(@NotNull Player player) {
        return player.isUnderWater();
    }

    private double getDepthUnderWater(Player player) {
        if (!isPlayerInWater(player)) return 0;

        double eyeY = player.getEyeY();
        int startY = (int) Math.floor(eyeY);

        int surfaceY = startY;
        for (int y = startY; y <= player.level().getMaxBuildHeight(); y++) {
            BlockPos pos = new BlockPos(player.getBlockX(), y, player.getBlockZ());
            BlockState state = player.level().getBlockState(pos);

            if (state.isAir()) {
                surfaceY = y;
                break;
            }

            if (!state.isAir() && !state.getBlock().toString().contains("water")) {
                BlockPos abovePos = pos.above();
                BlockState aboveState = player.level().getBlockState(abovePos);

                if (!aboveState.getBlock().toString().contains("water")) {
                    surfaceY = y;
                    break;
                }
            }
        }

        double depth = surfaceY - eyeY;
        return Math.max(0, depth);
    }
}