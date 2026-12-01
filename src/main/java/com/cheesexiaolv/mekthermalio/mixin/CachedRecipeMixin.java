package com.cheesexiaolv.mekthermalio.mixin;

import com.cheesexiaolv.mekthermalio.logic.MachineIoCycle;
import mekanism.api.recipes.cache.CachedRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 10.4 的 {@code CachedRecipe#process()} 同样在 {@code useEnergy(int)} 前表示“在加工”，
 * 在 {@code finishProcessing(int)} 后表示“完成一次”。
 */
@Mixin(value = CachedRecipe.class, remap = false)
public abstract class CachedRecipeMixin {

    @Inject(method = "process", at = @At(value = "INVOKE",
            target = "Lmekanism/api/recipes/cache/CachedRecipe;useEnergy(I)V"), require = 1, remap = false)
    private void mek_thermal_io$recordProcessing(CallbackInfo ci) {
        MachineIoCycle.recordProcessing();
    }

    @Inject(method = "process", at = @At(value = "INVOKE",
            target = "Lmekanism/api/recipes/cache/CachedRecipe;finishProcessing(I)V", shift = At.Shift.AFTER),
            require = 1, remap = false)
    private void mek_thermal_io$recordCompletion(CallbackInfo ci) {
        MachineIoCycle.recordCompletion();
    }
}
