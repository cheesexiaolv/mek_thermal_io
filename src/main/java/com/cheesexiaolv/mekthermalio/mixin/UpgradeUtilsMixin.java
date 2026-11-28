package com.cheesexiaolv.mekthermalio.mixin;

import com.cheesexiaolv.mekthermalio.registry.ModItems;
import com.cheesexiaolv.mekthermalio.registry.ModUpgrades;
import mekanism.api.Upgrade;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = UpgradeUtils.class, remap = false)
public abstract class UpgradeUtilsMixin {

    @Inject(method = "getItem", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void mek_thermal_io$getInsertionItem(Upgrade upgrade, CallbackInfoReturnable<Holder<Item>> cir) {
        if (upgrade == ModUpgrades.INSERTION) {
            cir.setReturnValue(ModItems.INSERT_UPGRADE);
        }
    }
}
