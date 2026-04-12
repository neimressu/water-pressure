package com.neimressu.pressure;

import com.neimressu.pressure.config.PressureConfig;
import com.neimressu.pressure.data.PressureDataGen;
import com.neimressu.pressure.data.ArmorProtectionData;
import com.neimressu.pressure.event.PressureHandler;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(PressureMod.MOD_ID)
public class PressureMod {
    public static final String MOD_ID = "pressuremod";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public PressureMod() {
        PressureConfig.register();
        MinecraftForge.EVENT_BUS.register(new PressureHandler());
        MinecraftForge.EVENT_BUS.register(new ForgeEvents());
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::gatherData);

        LOGGER.info("PressureMod initialized!");
    }

    public void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput packOutput = generator.getPackOutput();
        generator.addProvider(event.includeServer(), new PressureDataGen(packOutput));
    }

    public static class ForgeEvents {
        @SubscribeEvent
        public void onAddReloadListeners(AddReloadListenerEvent event) {
            event.addListener(new ArmorProtectionData());
            LOGGER.info("Registered ArmorProtectionData reload listener");
        }
    }
}