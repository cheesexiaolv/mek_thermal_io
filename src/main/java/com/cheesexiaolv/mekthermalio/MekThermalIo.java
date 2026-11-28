package com.cheesexiaolv.mekthermalio;

import com.cheesexiaolv.mekthermalio.config.ModConfig;
import com.cheesexiaolv.mekthermalio.registry.ModItems;
import com.mojang.logging.LogUtils;
import mekanism.common.registries.MekanismCreativeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

/**
 * Mek Thermal IO —— 把 Mekanism 机器的抽入/弹出换成 Thermal 系列的手感。
 *
 * <p>行为规格见 docs/design.md。
 */
@Mod(MekThermalIo.MODID)
public class MekThermalIo {
    public static final String MODID = "mek_thermal_io";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MekThermalIo(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("{} loaded", MODID);
        modContainer.registerConfig(Type.COMMON, ModConfig.SPEC);
        ModItems.ITEMS.register(modEventBus);
        modEventBus.addListener(BuildCreativeModeTabContentsEvent.class, MekThermalIo::addCreativeTabItems);
        MixinSelfCheck.register(modEventBus);
    }

    private static void addCreativeTabItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(MekanismCreativeTabs.MEKANISM.getKey())) {
            event.accept(ModItems.INSERT_UPGRADE.get());
        }
    }
}
