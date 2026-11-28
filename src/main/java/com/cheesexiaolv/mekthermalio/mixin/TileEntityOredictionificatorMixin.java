package com.cheesexiaolv.mekthermalio.mixin;

import com.cheesexiaolv.mekthermalio.logic.MachineIoCycle;
import mekanism.common.tile.machine.TileEntityOredictionificator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityOredictionificator.class, remap = false)
public abstract class TileEntityOredictionificatorMixin {

    @Shadow private boolean didProcess;

    @Inject(method = "onUpdateServer", at = @At("RETURN"), require = 1, remap = false)
    private void mek_thermal_io$recordConversion(CallbackInfoReturnable<Boolean> cir) {
        if (didProcess) {
            MachineIoCycle.recordCompletion();
        }
    }
}
