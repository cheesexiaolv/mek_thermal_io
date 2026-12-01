package com.cheesexiaolv.mekthermalio.registry;

import mekanism.api.Upgrade;

/**
 * 1.20.1 / Mekanism 10.4 线：向封闭枚举 {@code mekanism.api.Upgrade} 追加我们的常量。
 *
 * <p>10.4 与 10.7 的枚举结构不同：没有 CODEC/BY_ID/STREAM_CODEC，序列化靠 {@code ordinal()}
 * 与私有静态数组 {@code UPGRADES = values()}，所以 {@code mixins.UpgradeMixin} 必须同时
 * 追加枚举常量并替换 {@code UPGRADES} 数组，否则按索引反查会绕到别的升级上。
 */
public final class ModUpgrades {

    public static final String INSERTION_ENUM_NAME = "MEK_THERMAL_IO_INSERTION";
    /** 翻译键：{@code Upgrade#getTranslationKey()} 的注入用它。 */
    public static final String INSERTION_LANG_KEY = "mek_thermal_io.upgrade.insertion";
    public static final String INSERTION_DESC_LANG_KEY = "tooltip.mek_thermal_io.insert_upgrade";

    public static final Upgrade INSERTION = Upgrade.valueOf(INSERTION_ENUM_NAME);

    private ModUpgrades() {
    }
}
