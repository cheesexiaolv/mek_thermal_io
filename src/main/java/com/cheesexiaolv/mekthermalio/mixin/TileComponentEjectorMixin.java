package com.cheesexiaolv.mekthermalio.mixin;

import com.cheesexiaolv.mekthermalio.config.ModConfig;
import com.cheesexiaolv.mekthermalio.logic.MachineIoCycle;
import com.cheesexiaolv.mekthermalio.logic.MachineIoCycle.CycleEjector;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.text.EnumColor;
import mekanism.common.lib.inventory.TileTransitRequest;
import mekanism.common.lib.inventory.TransitRequest.TransitResponse;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.ISlotInfo;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.transmitter.TileEntityLogisticalTransporterBase;
import mekanism.common.util.InventoryUtils;
import mekanism.common.util.WorldUtils;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.20.1 / Mekanism 10.4 的弹出覆盖。
 *
 * <p>与 10.7 的差异：{@code outputItems(ConfigInfo)} 不带 facing；面集合走
 * {@code ConfigInfo#getSidesForData(DataType)}；目标容器通过 {@code WorldUtils.getTileEntity} +
 * {@code TileTransitRequest#addToInventory} / 运输机 {@code insert}。
 */
@Mixin(value = TileComponentEjector.class, remap = false)
public abstract class TileComponentEjectorMixin implements CycleEjector {

    private static final int MEK_THERMAL_IO_MAX_PASSES_PER_SIDE = 512;

    @Shadow
    @Final
    private TileEntityMekanism tile;
    @Shadow
    @Final
    private Map<TransmissionType, ConfigInfo> configInfo;
    @Shadow
    private EnumColor outputColor;
    @Shadow
    private int tickDelay;

    @Shadow
    public abstract boolean isEjecting(ConfigInfo info, TransmissionType type);

    @Shadow
    protected abstract void eject(TransmissionType type, ConfigInfo info);

    @Shadow
    protected abstract void outputItems(ConfigInfo info);

    @WrapOperation(method = "tickServer", at = @At(value = "INVOKE",
            target = "Lmekanism/common/tile/component/TileComponentEjector;isEjecting(Lmekanism/common/tile/component/config/ConfigInfo;Lmekanism/common/lib/transmitter/TransmissionType;)Z"),
            require = 1, remap = false)
    private boolean mek_thermal_io$deferUntilAfterProcessing(TileComponentEjector ejector, ConfigInfo info,
            TransmissionType type, Operation<Boolean> original) {
        if (!ModConfig.thermalEjectEnabled()) {
            return original.call(ejector, info, type);
        }
        return !(mek_thermal_io$isTimedType(type) && MachineIoCycle.deferEjection(tile, this))
                && original.call(ejector, info, type);
    }

    @Override
    public void mek_thermal_io$ejectCycle() {
        if (!ModConfig.thermalEjectEnabled()) {
            return;
        }
        for (Map.Entry<TransmissionType, ConfigInfo> entry : configInfo.entrySet()) {
            TransmissionType type = entry.getKey();
            ConfigInfo info = entry.getValue();
            if (!mek_thermal_io$isTimedType(type) || !isEjecting(info, type)) {
                continue;
            }
            if (type == TransmissionType.ITEM) {
                outputItems(info);
            } else {
                eject(type, info);
            }
        }
    }

    @Unique
    private static boolean mek_thermal_io$isTimedType(TransmissionType type) {
        return type == TransmissionType.ITEM || type == TransmissionType.FLUID || type.isChemical();
    }

    @Inject(method = "outputItems", at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void mek_thermal_io$outputItems(ConfigInfo info, CallbackInfo ci) {
        if (!ModConfig.thermalEjectEnabled()) {
            return;
        }
        ci.cancel();
        tickDelay = 0;
        ServerLevel level = (ServerLevel) tile.getLevel();
        for (DataType dataType : info.getSupportedDataTypes()) {
            if (!dataType.canOutput()) {
                continue;
            }
            ISlotInfo slotInfo = info.getSlotInfo(dataType);
            if (!(slotInfo instanceof InventorySlotInfo slots) || slots.getSlots().isEmpty()) {
                continue;
            }
            for (Direction side : info.getSidesForData(dataType)) {
                mek_thermal_io$ejectToSide(level, side, slots);
            }
        }
    }

    @Unique
    private boolean mek_thermal_io$ejectToSide(ServerLevel level, Direction side, InventorySlotInfo slots) {
        BlockEntity target = WorldUtils.getTileEntity(level, tile.getBlockPos().relative(side));
        if (target == null) {
            return false;
        }
        int perSlotLimit = ModConfig.ejectPerSlotLimit();
        if (perSlotLimit > 0) {
            return mek_thermal_io$ejectLimited(target, side, slots, perSlotLimit);
        }
        boolean sent = false;
        for (int pass = 0; pass < MEK_THERMAL_IO_MAX_PASSES_PER_SIDE; pass++) {
            TileTransitRequest request = InventoryUtils.getEjectItemMap(tile, side, slots.getSlots());
            if (request.isEmpty()) {
                break;
            }
            boolean moved = false;
            while (!request.isEmpty()) {
                TransitResponse response = mek_thermal_io$eject(request, target, side);
                if (response.isEmpty()) {
                    break;
                }
                response.useAll();
                moved = true;
                sent = true;
            }
            if (!moved) {
                break;
            }
        }
        return sent;
    }

    @Unique
    private TransitResponse mek_thermal_io$eject(TileTransitRequest request, BlockEntity target, Direction side) {
        if (target instanceof TileEntityLogisticalTransporterBase transporter) {
            return transporter.getTransmitter().insert(tile, request, outputColor, true, 0);
        }
        return request.addToInventory(target, side, 0, false);
    }

    @Unique
    private boolean mek_thermal_io$ejectLimited(BlockEntity target, Direction side, InventorySlotInfo slots, int limit) {
        IItemHandler handler = target.getCapability(ForgeCapabilities.ITEM_HANDLER, side.getOpposite())
                .resolve().orElse(null);
        if (handler == null) {
            return false;
        }
        boolean sent = false;
        for (IInventorySlot slot : slots.getSlots()) {
            int remaining = limit;
            while (remaining > 0 && !slot.isEmpty()) {
                ItemStack simulated = slot.extractItem(Math.min(remaining, slot.getCount()), Action.SIMULATE,
                        AutomationType.EXTERNAL);
                if (simulated.isEmpty()) {
                    break;
                }
                int acceptable = simulated.getCount() - ItemHandlerHelper.insertItem(handler, simulated, true).getCount();
                if (acceptable <= 0) {
                    break;
                }
                ItemStack extracted = slot.extractItem(acceptable, Action.EXECUTE, AutomationType.EXTERNAL);
                if (extracted.isEmpty()) {
                    break;
                }
                ItemStack remainder = ItemHandlerHelper.insertItem(handler, extracted, false);
                int moved = extracted.getCount() - remainder.getCount();
                if (moved <= 0) {
                    ItemStack back = slot.insertItem(extracted, Action.EXECUTE, AutomationType.INTERNAL);
                    mek_thermal_io$dropOverflow(back);
                    break;
                }
                sent = true;
                remaining -= moved;
                if (!remainder.isEmpty()) {
                    ItemStack back = slot.insertItem(remainder, Action.EXECUTE, AutomationType.INTERNAL);
                    mek_thermal_io$dropOverflow(back);
                    break;
                }
            }
        }
        return sent;
    }

    @Unique
    private void mek_thermal_io$dropOverflow(ItemStack stack) {
        if (!stack.isEmpty() && tile.getLevel() instanceof ServerLevel level) {
            Containers.dropItemStack(level, tile.getBlockPos().getX() + 0.5, tile.getBlockPos().getY() + 0.5,
                    tile.getBlockPos().getZ() + 0.5, stack);
        }
    }

    @ModifyArg(method = "eject", at = @At(value = "INVOKE",
            target = "Lmekanism/common/util/ChemicalUtil;emit(Ljava/util/Set;Lmekanism/api/chemical/IChemicalTank;Lnet/minecraft/world/level/block/entity/BlockEntity;J)V"),
            index = 3, require = 1, remap = false)
    private long mek_thermal_io$chemicalRate(long originalRate) {
        // emit 内部按罐内可用量取 min，这里给上限即「能弹多少弹多少」
        return ModConfig.thermalEjectEnabled() ? Long.MAX_VALUE : originalRate;
    }

    @ModifyArg(method = "eject", at = @At(value = "INVOKE",
            target = "Lmekanism/common/util/FluidUtils;emit(Ljava/util/Set;Lmekanism/api/fluid/IExtendedFluidTank;Lnet/minecraft/world/level/block/entity/BlockEntity;I)V"),
            index = 3, require = 1, remap = false)
    private int mek_thermal_io$fluidRate(int originalRate) {
        return ModConfig.thermalEjectEnabled() ? Integer.MAX_VALUE : originalRate;
    }
}
