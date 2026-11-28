package com.cheesexiaolv.mekthermalio;

import com.cheesexiaolv.mekthermalio.registry.ModItems;
import com.mojang.logging.LogUtils;
import mekanism.common.registries.MekanismCreativeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

/**
 * Mek Thermal IO —— 把 Mekanism 机器的抽入/弹出换成 Thermal 系列的手感。
 *
 * <p>行为规格见 docs/design.md；codex 交接清单见 PLAN.md。
 */
@Mod(MekThermalIo.MODID)
public class MekThermalIo {
    public static final String MODID = "mek_thermal_io";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MekThermalIo(IEventBus modEventBus) {
        LOGGER.info("{} loaded", MODID);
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
