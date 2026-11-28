package com.cheesexiaolv.mekthermalio.mixin;

import com.cheesexiaolv.mekthermalio.logic.AutoInsertHandler;
import com.cheesexiaolv.mekthermalio.logic.MachineIoCycle;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Set;
import mekanism.api.Upgrade;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.interfaces.ISideConfiguration;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityMekanism.class, remap = false)
public class TileEntityMekanismMixin {

    @Unique
    private AutoInsertHandler mek_thermal_io$autoInsert;
    @Unique
    private MachineIoCycle mek_thermal_io$ioCycle;

    @Inject(method = "getSupportedUpgrade", at = @At("RETURN"), cancellable = true, require = 1, remap = false)
    private void mek_thermal_io$addInsertionSupport(CallbackInfoReturnable<Set<Upgrade>> cir) {
        TileEntityMekanism tile = (TileEntityMekanism) (Object) this;
        if (tile.supportsUpgrades() && tile instanceof ISideConfiguration machine) {
            cir.setReturnValue(AutoInsertHandler.withInsertionSupport(machine, cir.getReturnValue()));
        }
    }

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/tile/base/TileEntityMekanism;onUpdateServer()Z"), require = 1, remap = false)
    private static boolean mek_thermal_io$runAndTransfer(TileEntityMekanism tile, Operation<Boolean> original) {
        if (!(tile.getLevel() instanceof ServerLevel level) || !(tile instanceof ISideConfiguration)) {
            return original.call(tile);
        }
        TileEntityMekanismMixin machine = (TileEntityMekanismMixin) (Object) tile;
        if (machine.mek_thermal_io$ioCycle == null) {
            machine.mek_thermal_io$ioCycle = new MachineIoCycle(tile);
        }
        MachineIoCycle cycle = machine.mek_thermal_io$ioCycle;
        MachineIoCycle previous = cycle.beginTick();
        boolean sendUpdate;
        try {
            sendUpdate = original.call(tile);
        } finally {
            MachineIoCycle.restore(previous);
        }
        int transfers = cycle.transfersDue();
        boolean canPull = AutoInsertHandler.hasUpgrade(tile);
        if (!canPull) {
            machine.mek_thermal_io$autoInsert = null;
        }
        for (int i = 0; i < transfers; i++) {
            cycle.eject();
            if (canPull) {
                if (machine.mek_thermal_io$autoInsert == null) {
                    machine.mek_thermal_io$autoInsert = new AutoInsertHandler(level, tile.getBlockPos());
                }
                machine.mek_thermal_io$autoInsert.pull(tile);
            }
        }
        return sendUpdate;
    }
}
