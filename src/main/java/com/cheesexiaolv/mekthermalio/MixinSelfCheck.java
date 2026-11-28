package com.cheesexiaolv.mekthermalio;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * 启动期自检：强制加载所有 mixin 目标类，让"注入点失配"在启动阶段就炸出来，
 * 而不是等到玩家放下机器才在日志里静默失效（工作区不变量：注入点失配必须显式化）。
 *
 * <p>新增 mixin 目标时必须把类名加进 {@link #MIXIN_TARGETS}，并在
 * {@code FMLCommonSetupEvent}（mod bus）阶段执行——此时 Forge 配置已加载。
 *
 * <p>用 {@code Class.forName(name, false, loader)}（不初始化）：只触发类加载与 mixin 应用，
 * 不跑目标类自己的静态初始化，避免在 setup 阶段提前碰注册表/配置。
 */
public final class MixinSelfCheck {

    private static final String[] MIXIN_TARGETS = {
            // 自动弹出组件（outputItems 替换 + 流体/化学品 emit 放开 + 按周期弹出钩子）
            "mekanism.common.tile.component.TileComponentEjector",
            // 自建升级类型（向 Upgrade 枚举追加 INSERTION）
            "mekanism.api.Upgrade",
            // 卸载时把 INSERTION 换回我们的物品
            "mekanism.common.util.UpgradeUtils",
            // 机器统一 server tick（周期驱动入口）
            "mekanism.common.tile.base.TileEntityMekanism",
            // 周期检测：缓存配方 / 公式装配机 / 矿石词典机
            "mekanism.api.recipes.cache.CachedRecipe",
            "mekanism.common.tile.machine.TileEntityFormulaicAssemblicator",
            "mekanism.common.tile.machine.TileEntityOredictionificator",
    };

    private MixinSelfCheck() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(FMLCommonSetupEvent.class, MixinSelfCheck::onCommonSetup);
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
