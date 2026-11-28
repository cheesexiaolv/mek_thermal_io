package com.cheesexiaolv.mekthermalio.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * 本模组的配置（COMMON，落在 {@code config/mek_thermal_io-common.toml}）。
 *
 * <p>所有取值都通过下面的静态方法读取，并在配置尚未加载时回退到默认值——
 * mixin 可能比配置加载更早被触达，直接 {@code get()} 会抛
 * {@code IllegalStateException: Cannot get config value before config is loaded}。
 */
public final class ModConfig {

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue IDLE_INTERVAL_TICKS = BUILDER
            .comment("待机时抽入/弹出的间隔（tick）。默认 20（1 秒）。",
                    "Idle interval between IO rounds, in ticks. Default 20 (1 second).")
            .defineInRange("idleIntervalTicks", 20, 1, 72000);

    public static final ModConfigSpec.BooleanValue THERMAL_EJECT = BUILDER
            .comment("是否用本模组的「按运行周期、全量」弹出覆盖 Mekanism 原版弹出。",
                    "关闭 = 恢复原版：物品每 10 tick 一次、流体/化学品受 Mekanism config 限速。",
                    "抽入（抽入升级）不受此开关影响，始终按运行周期工作。",
                    "Whether the cycle-based full-drain ejection replaces Mekanism's vanilla ejection.",
                    "Disabling restores vanilla behaviour. Auto-insert is NOT affected.")
            .define("thermalEjectEnabled", true);

    public static final ModConfigSpec.IntValue EJECT_PER_SLOT_LIMIT = BUILDER
            .comment("每轮每个输出槽最多弹出的物品数量。0 = 不限（默认，尽量推空）。",
                    ">0 时该面改走直连插入（不再经过 Mekanism 运输机的颜色/物流逻辑），",
                    "以做到精确按格限流；工厂里同一物品的多个输出槽会各自按此上限计算。",
                    "Max items ejected per output slot per IO round. 0 = unlimited.")
            .defineInRange("ejectPerSlotLimit", 0, 0, 1_000_000);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ModConfig() {
    }

    public static int idleIntervalTicks() {
        return SPEC.isLoaded() ? IDLE_INTERVAL_TICKS.get() : 20;
    }

    public static boolean thermalEjectEnabled() {
        return !SPEC.isLoaded() || THERMAL_EJECT.get();
    }

    public static int ejectPerSlotLimit() {
        return SPEC.isLoaded() ? EJECT_PER_SLOT_LIMIT.get() : 0;
    }
}
