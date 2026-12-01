package com.cheesexiaolv.mekthermalio;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * 启动期自检：强制加载所有 mixin 目标类，让注入点失配在启动阶段就炸出来。
 *
 * <p>用 {@code Class.forName(name, false, loader)}（不初始化）：只触发类加载与 mixin 应用。
 */
public final class MixinSelfCheck {

    private static final String[] MIXIN_TARGETS = {
            // 自动弹出组件（outputItems 替换 + 流体/化学品 emit 放开 + 周期弹出钩子）
            "mekanism.common.tile.component.TileComponentEjector",
            // 自建升级类型（向 Upgrade 枚举追加 INSERTION）
            "mekanism.api.Upgrade",
            // 卸载时把 INSERTION 换回我们的物品
            "mekanism.common.util.UpgradeUtils",
            // 机器统一 server tick（周期驱动入口）
            "mekanism.common.tile.base.TileEntityMekanism",
            // 周期检测：配方缓存
            "mekanism.api.recipes.cache.CachedRecipe",
    };

    private MixinSelfCheck() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(MixinSelfCheck::onCommonSetup);
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ClassLoader loader = MixinSelfCheck.class.getClassLoader();
            for (String target : MIXIN_TARGETS) {
                try {
                    Class.forName(target, false, loader);
                    MekThermalIo.LOGGER.info("mixin target ok: {}", target);
                } catch (ClassNotFoundException e) {
                    throw new IllegalStateException("mixin target missing (mekanism version mismatch?): " + target, e);
                }
            }
        });
    }
}
