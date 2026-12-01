package com.cheesexiaolv.mekthermalio.mixin;

import com.cheesexiaolv.mekthermalio.registry.ModUpgrades;
import java.util.Arrays;
import mekanism.api.Upgrade;
import mekanism.api.text.APILang;
import mekanism.api.text.EnumColor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mekanism 10.4 的 {@code Upgrade} 是封闭枚举：没有 CODEC/BY_ID，序列化用 {@code ordinal()}
 * + 私有静态 {@code UPGRADES = values()}。这里在 {@code <clinit>} 尾部追加我们的常量，
 * 并替换 {@code UPGRADES} 数组，保证 {@code byIndexStatic} 能查到。
 *
 * <p>名称/描述的语言串借用一个 APILang 常量占位，真正的文本由下面两个注入覆盖。
 */
@Mixin(value = Upgrade.class, remap = false)
public abstract class UpgradeMixin {

    @Shadow
    @Final
    @Mutable
    private static Upgrade[] $VALUES;

    @Shadow
    @Final
    @Mutable
    private static Upgrade[] UPGRADES;

    @Invoker("<init>")
    private static Upgrade mek_thermal_io$createUpgrade(String enumName, int ordinal, String serializedName,
            APILang nameLang, APILang descLang, int maxStack, EnumColor color) {
        throw new AssertionError();
    }

    @Inject(method = "<clinit>", at = @At("TAIL"), require = 1, remap = false)
    private static void mek_thermal_io$appendUpgrade(CallbackInfo ci) {
        // 必须同时追加到 $VALUES（Enum.valueOf / values() 用它）与 Mekanism 自己的 UPGRADES 缓存
        // （byIndexStatic 用它），否则 valueOf 找不到、按 ordinal 反查又会绕到别的升级上。
        int ordinal = $VALUES.length;
        Upgrade insertion = mek_thermal_io$createUpgrade(ModUpgrades.INSERTION_ENUM_NAME, ordinal,
                "mek_thermal_io_insertion", APILang.UPGRADE_ANCHOR, APILang.UPGRADE_ANCHOR_DESCRIPTION, 1, EnumColor.AQUA);
        Upgrade[] values = Arrays.copyOf($VALUES, ordinal + 1);
        values[ordinal] = insertion;
        $VALUES = values;

        Upgrade[] upgrades = Arrays.copyOf(UPGRADES, ordinal + 1);
        upgrades[ordinal] = insertion;
        UPGRADES = upgrades;
    }

    @Inject(method = "getTranslationKey", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void mek_thermal_io$name(CallbackInfoReturnable<String> cir) {
        if ((Object) this == ModUpgrades.INSERTION) {
            cir.setReturnValue(ModUpgrades.INSERTION_LANG_KEY);
        }
    }

    @Inject(method = "getDescription", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void mek_thermal_io$description(CallbackInfoReturnable<Component> cir) {
        if ((Object) this == ModUpgrades.INSERTION) {
            cir.setReturnValue(Component.translatable(ModUpgrades.INSERTION_DESC_LANG_KEY));
        }
    }
}
