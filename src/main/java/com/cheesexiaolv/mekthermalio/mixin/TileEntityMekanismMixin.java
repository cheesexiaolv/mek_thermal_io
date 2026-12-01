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

/**
 * 1.20.1 / Mekanism 10.4：包住 {@code TileEntityMekanism.tickServer} 里的
 * {@code onUpdateServer()} 调用（10.4 的 onUpdateServer 返回 void），按周期驱动 IO；
 * 并把「抽入」常量加进机器的 supported-upgrade 集合。
 */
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
            target = "Lmekanism/common/tile/base/TileEntityMekanism;onUpdateServer()V"), require = 1, remap = false)
    private static void mek_thermal_io$runAndTransfer(TileEntityMekanism tile, Operation<Void> original) {
        if (!(tile.getLevel() instanceof ServerLevel level) || !(tile instanceof ISideConfiguration)) {
            original.call(tile);
            return;
        }
        TileEntityMekanismMixin machine = (TileEntityMekanismMixin) (Object) tile;
        if (machine.mek_thermal_io$ioCycle == null) {
            machine.mek_thermal_io$ioCycle = new MachineIoCycle(tile);
        }
        MachineIoCycle cycle = machine.mek_thermal_io$ioCycle;
        MachineIoCycle previous = cycle.beginTick();
        try {
            original.call(tile);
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
    }
}
