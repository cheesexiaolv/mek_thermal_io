package com.cheesexiaolv.mekthermalio;

import com.cheesexiaolv.mekthermalio.config.ModConfig;
import com.cheesexiaolv.mekthermalio.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Mek Thermal IO —— 把 Mekanism 机器的抽入/弹出换成 Thermal 系列的手感。
 *
 * <p>1.20.1 / Forge 47 线。行为规格见 docs/design.md。
 */
@Mod(MekThermalIo.MODID)
public class MekThermalIo {
    public static final String MODID = "mek_thermal_io";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MekThermalIo() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        LOGGER.info("{} loaded", MODID);
        ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.COMMON, ModConfig.SPEC);
        ModItems.ITEMS.register(modBus);
        MixinSelfCheck.register(modBus);
    }
}
