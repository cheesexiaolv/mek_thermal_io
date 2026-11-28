package com.cheesexiaolv.mekthermalio.mixin;

import com.cheesexiaolv.mekthermalio.logic.MachineIoCycle;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.common.tile.machine.TileEntityFormulaicAssemblicator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityFormulaicAssemblicator.class, remap = false)
public abstract class TileEntityFormulaicAssemblicatorMixin {

    @Inject(method = "onUpdateServer", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lmekanism/common/capabilities/energy/MachineEnergyContainer;extract(JLmekanism/api/Action;Lmekanism/api/AutomationType;)J"),
            require = 1, remap = false)
    private void mek_thermal_io$recordProgress(CallbackInfoReturnable<Boolean> cir) {
        MachineIoCycle.recordProcessing();
    }

    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/tile/machine/TileEntityFormulaicAssemblicator;doSingleCraft()Z"),
            require = 1, remap = false)
    private boolean mek_thermal_io$recordCraft(TileEntityFormulaicAssemblicator tile, Operation<Boolean> original) {
        boolean crafted = original.call(tile);
        if (crafted) {
            MachineIoCycle.recordCompletion();
        }
        return crafted;
    }
}
