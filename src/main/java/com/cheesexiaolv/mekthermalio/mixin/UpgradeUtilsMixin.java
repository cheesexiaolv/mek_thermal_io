package com.cheesexiaolv.mekthermalio.mixin;

import com.cheesexiaolv.mekthermalio.registry.ModItems;
import com.cheesexiaolv.mekthermalio.registry.ModUpgrades;
import mekanism.api.Upgrade;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mekanism 10.4 的 {@code UpgradeUtils#getStack} 是对枚举常量的 switch —— 运行时追加的常量会
 * 落到 default 分支（Java 17 的穷尽 switch 对未知枚举值会抛 MatchException）。
 * 因此在 HEAD 拦下我们的常量，返回本模组的升级物品。
 */
@Mixin(value = UpgradeUtils.class, remap = false)
public abstract class UpgradeUtilsMixin {

    @Inject(method = "getStack(Lmekanism/api/Upgrade;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void mek_thermal_io$getStack(Upgrade upgrade, CallbackInfoReturnable<ItemStack> cir) {
        if (upgrade == ModUpgrades.INSERTION) {
            cir.setReturnValue(new ItemStack(ModItems.INSERT_UPGRADE.get()));
        }
    }

    @Inject(method = "getStack(Lmekanism/api/Upgrade;I)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void mek_thermal_io$getStackCount(Upgrade upgrade, int count, CallbackInfoReturnable<ItemStack> cir) {
        if (upgrade == ModUpgrades.INSERTION) {
            cir.setReturnValue(new ItemStack(ModItems.INSERT_UPGRADE.get(), count));
        }
    }
}
