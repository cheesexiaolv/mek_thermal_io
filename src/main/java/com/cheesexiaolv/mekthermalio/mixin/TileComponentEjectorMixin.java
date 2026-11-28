package com.cheesexiaolv.mekthermalio.mixin;

import com.cheesexiaolv.mekthermalio.logic.MachineIoCycle;
import com.cheesexiaolv.mekthermalio.logic.MachineIoCycle.CycleEjector;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.text.EnumColor;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.content.network.transmitter.LogisticalTransporterBase;
import mekanism.common.lib.inventory.HandlerTransitRequest;
import mekanism.common.lib.inventory.TransitRequest.TransitResponse;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.util.EnumUtils;
import mekanism.common.util.InventoryUtils;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileComponentEjector.class, remap = false)
public abstract class TileComponentEjectorMixin implements CycleEjector {

    @Shadow @Final private TileEntityMekanism tile;
    @Shadow @Final private Map<TransmissionType, ConfigInfo> configInfo;
    @Shadow @Final private Function<LogisticalTransporterBase, EnumColor> outputColorFunction;
    @Shadow private int tickDelay;

    @Shadow
    protected abstract Set<Direction> getSidesForData(ConfigInfo info, Direction facing, DataType dataType);

    @Shadow
    protected abstract IItemHandler getHandler(Direction side);

    @Shadow
    public abstract boolean isEjecting(ConfigInfo info, TransmissionType type);

    @Shadow
    protected abstract void eject(TransmissionType type, Direction facing, ConfigInfo info);

    @Shadow
    protected abstract void outputItems(Direction facing, ConfigInfo info);

    @Unique
    private final Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> mek_thermal_io$itemTargets =
            new EnumMap<>(Direction.class);

    @Unique
    private int mek_thermal_io$firstOutputSide;

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/tile/component/TileComponentEjector;isEjecting(Lmekanism/common/tile/component/config/ConfigInfo;Lmekanism/common/lib/transmitter/TransmissionType;)Z"),
            require = 1, remap = false)
    private boolean mek_thermal_io$deferUntilAfterProcessing(TileComponentEjector ejector, ConfigInfo info,
            TransmissionType type, Operation<Boolean> original) {
        return !(mek_thermal_io$isTimedType(type) && MachineIoCycle.deferEjection(tile, this))
                && original.call(ejector, info, type);
    }

    @Override
    public void mek_thermal_io$ejectCycle() {
        Direction facing = tile.facingSupplier.get();
        for (TransmissionType type : EnumUtils.TRANSMISSION_TYPES) {
            if (!mek_thermal_io$isTimedType(type)) {
                continue;
            }
            ConfigInfo info = configInfo.get(type);
            if (info != null && isEjecting(info, type)) {
                if (type == TransmissionType.ITEM) {
                    outputItems(facing, info);
                } else {
                    eject(type, facing, info);
                }
            }
        }
    }

    @Unique
    private static boolean mek_thermal_io$isTimedType(TransmissionType type) {
        return type == TransmissionType.ITEM || type == TransmissionType.FLUID || type == TransmissionType.CHEMICAL;
    }

    @Inject(method = "outputItems", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void mek_thermal_io$outputItems(Direction facing, ConfigInfo info, CallbackInfo ci) {
        tickDelay = 0;
        ci.cancel();
        ServerLevel level = (ServerLevel) tile.getLevel();
        Map<Direction, InventorySlotInfo> outputs = null;
        for (DataType type : info.getSupportedDataTypes()) {
            if (type.canOutput() && info.getSlotInfo(type) instanceof InventorySlotInfo slots && !slots.isEmpty()) {
                for (Direction side : getSidesForData(info, facing, type)) {
                    if (outputs == null) {
                        outputs = new EnumMap<>(Direction.class);
                    }
                    outputs.put(side, slots);
                }
            }
        }
        if (outputs == null) {
            return;
        }
        int startSide = mek_thermal_io$firstOutputSide;
        boolean advanced = false;
        for (int offset = 0; offset < EnumUtils.DIRECTIONS.length; offset++) {
            int index = (startSide + offset) % EnumUtils.DIRECTIONS.length;
            Direction side = EnumUtils.DIRECTIONS[index];
            InventorySlotInfo slots = outputs.get(side);
            if (slots != null && !slots.isEmpty() && mek_thermal_io$ejectToSide(level, side, slots) && !advanced) {
                mek_thermal_io$firstOutputSide = (index + 1) % EnumUtils.DIRECTIONS.length;
                advanced = true;
            }
        }
    }

    /** 单轮最多重建几次请求（防呆；正常情况槽里有多少就几次）。 */
    private static final int MEK_THERMAL_IO_MAX_PASSES_PER_SIDE = 512;

    /**
     * 把某个输出面的输出槽推到推不动为止。
     *
     * <p>为什么要「重建请求」的多趟循环：Mekanism 的 {@code BasicInventorySlot#extractItem} 按
     * {@code IItemHandler} 契约把单次返回值夹到 {@code getMaxStackSize()}（通常 64），而
     * {@code InventoryUtils.getEjectItemMap} 也是靠它做模拟。所以一次请求最多只会带 64/格——
     * 槽里堆得更多时（堆叠升级、工厂叠加产出）必须重建请求再来一趟，否则待机时就会出现
     * 「每轮每格只弹 64」的现象。单趟里已经搬完的部分不会重复搬：每趟都重新从剩余量模拟。
     */
    @Unique
    private boolean mek_thermal_io$ejectToSide(ServerLevel level, Direction side, InventorySlotInfo slots) {
        IItemHandler target = mek_thermal_io$itemTargets.computeIfAbsent(side,
                direction -> Capabilities.ITEM.createCache(
                        level, tile.getBlockPos().relative(direction), direction.getOpposite())).getCapability();
        IItemHandler source = getHandler(side);
        if (target == null || source == null) {
            return false;
        }
        boolean sent = false;
        for (int pass = 0; pass < MEK_THERMAL_IO_MAX_PASSES_PER_SIDE; pass++) {
            HandlerTransitRequest request = InventoryUtils.getEjectItemMap(source, slots.getSlots());
            if (request.isEmpty()) {
                break;
            }
            boolean movedThisPass = false;
            while (!request.isEmpty()) {
                TransitResponse response = request.eject(tile, target, 0, outputColorFunction);
                if (response.isEmpty()) {
                    break;
                }
                response.useAll();
                movedThisPass = true;
                sent = true;
            }
            if (!movedThisPass) {
                // 目标拒收（仓满 / 过滤）——本轮到此为止，剩下的留给下一轮
                break;
            }
        }
        return sent;
    }

    @ModifyArg(
            method = "eject",
            at = @At(value = "INVOKE", target = "Lmekanism/common/util/ChemicalUtil;emit(Ljava/util/Collection;Lmekanism/api/chemical/IChemicalTank;J)V"),
            index = 2, require = 1, remap = false
    )
    private long mek_thermal_io$chemicalRate(Collection<?> targets, IChemicalTank tank, long originalRate) {
        return tank.getStored();
    }

    @ModifyArg(
            method = "eject",
            at = @At(value = "INVOKE", target = "Lmekanism/common/util/FluidUtils;emit(Ljava/util/Collection;Lmekanism/api/fluid/IExtendedFluidTank;I)V"),
            index = 2, require = 1, remap = false
    )
    private int mek_thermal_io$fluidRate(Collection<?> targets, IExtendedFluidTank tank, int originalRate) {
        return tank.getFluidAmount();
    }
}
