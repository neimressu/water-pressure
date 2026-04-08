package com.neimressu.pressure;

import com.neimressu.pressure.config.PressureConfig;
import com.neimressu.pressure.event.PressureHandler;
import net.minecraftforge.common.MinecraftForge;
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
        FMLJavaModLoadingContext.get().getModEventBus().addListener(PressureConfig::onLoad);
        LOGGER.info("PressureMod initialized!");
    }
}