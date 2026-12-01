package com.cheesexiaolv.mekthermalio.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 1.20.1 / Forge 47 线的配置（COMMON，落在 {@code config/mek_thermal_io-common.toml}）。
 *
 * <p>读取统一走下面的静态方法，配置未加载时回退默认值——mixin 可能比配置加载更早被触达。
 */
public final class ModConfig {

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.IntValue IDLE_INTERVAL_TICKS = BUILDER
            .comment("待机时抽入/弹出的间隔（tick）。默认 20（1 秒）。",
                    "Idle interval between IO rounds, in ticks. Default 20 (1 second).")
            .defineInRange("idleIntervalTicks", 20, 1, 72000);

    public static final ForgeConfigSpec.BooleanValue THERMAL_EJECT = BUILDER
            .comment("是否用本模组的「按运行周期、全量」弹出覆盖 Mekanism 原版弹出。",
                    "关闭 = 恢复原版：物品每 10 tick 一次、流体/化学品受 Mekanism 限速。抽入不受影响。",
                    "Whether the cycle-based full-drain ejection replaces Mekanism's vanilla ejection.")
            .define("thermalEjectEnabled", true);

    public static final ForgeConfigSpec.IntValue EJECT_PER_SLOT_LIMIT = BUILDER
            .comment("每轮每个输出槽最多弹出的物品数量。0 = 不限（默认，尽量推空）。",
                    "Max items ejected per output slot per IO round. 0 = unlimited.")
            .defineInRange("ejectPerSlotLimit", 0, 0, 1_000_000);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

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
