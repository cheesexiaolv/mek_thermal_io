package com.cheesexiaolv.mekthermalio.logic;

import com.cheesexiaolv.mekthermalio.registry.ModUpgrades;
import java.util.AbstractSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.Upgrade;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.FluidSlotInfo;
import mekanism.common.tile.component.config.slot.ISlotInfo;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.interfaces.ISideConfiguration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;

/**
 * 1.20.1 / Mekanism 10.4 的抽入：从配置为 INPUT / INPUT_OUTPUT 的面，把相邻容器的
 * 物品与流体拉进机器对应的输入槽 / 输入罐。
 *
 * <p>化学品（气体等）在 1.20.1 走不同的 Forge capability，留待下一步补齐；
 * 当前版本覆盖物品与流体。
 */
public final class AutoInsertHandler {

    private static final List<TransmissionType> PULL_TYPES =
            List.of(TransmissionType.ITEM, TransmissionType.FLUID);
    private static final List<DataType> INPUT_TYPES = List.of(DataType.INPUT, DataType.INPUT_OUTPUT);

    private final ServerLevel level;
    private final BlockPos machinePos;

    public AutoInsertHandler(ServerLevel level, BlockPos machinePos) {
        this.level = level;
        this.machinePos = machinePos.immutable();
    }

    public static boolean hasUpgrade(TileEntityMekanism tile) {
        TileComponentUpgrade upgrades = tile.getComponent();
        return upgrades != null && upgrades.isUpgradeInstalled(ModUpgrades.INSERTION);
    }

    /** 机器是否在物品/流体里有输入容器（决定它是否“支持”抽入升级）。 */
    public static boolean supportsInsertion(ISideConfiguration machine) {
        TileComponentConfig config = machine.getConfig();
        if (config == null) {
            return false;
        }
        for (TransmissionType type : PULL_TYPES) {
            ConfigInfo info = config.getConfig(type);
            if (info == null) {
                continue;
            }
            for (DataType dataType : INPUT_TYPES) {
                if (inputContainers(info, dataType) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    public static ISlotInfo inputContainers(ConfigInfo info, DataType dataType) {
        ISlotInfo slotInfo = info.getSlotInfo(dataType);
        if (slotInfo instanceof InventorySlotInfo inventory && !inventory.getSlots().isEmpty() && inventory.canInput()) {
            return inventory;
        }
        if (slotInfo instanceof FluidSlotInfo fluid && !fluid.getTanks().isEmpty() && fluid.canInput()) {
            return fluid;
        }
        return null;
    }

    public static Set<Upgrade> withInsertionSupport(ISideConfiguration machine, Set<Upgrade> original) {
        return new AbstractSet<>() {
            @Override
            public boolean contains(Object o) {
                if (o == ModUpgrades.INSERTION) {
                    return supportsInsertion(machine);
                }
                return original.contains(o);
            }

            @Override
            public Iterator<Upgrade> iterator() {
                return original.iterator();
            }

            @Override
            public int size() {
                return original.size() + (supportsInsertion(machine) ? 1 : 0);
            }
        };
    }

    public void pull(TileEntityMekanism tile) {
        ISideConfiguration machine = (ISideConfiguration) tile;
        TileComponentConfig config = machine.getConfig();
        if (config == null) {
            return;
        }
        for (TransmissionType type : PULL_TYPES) {
            ConfigInfo info = config.getConfig(type);
            if (info == null) {
                continue;
            }
            for (DataType dataType : INPUT_TYPES) {
                ISlotInfo slotInfo = inputContainers(info, dataType);
                if (slotInfo == null) {
                    continue;
                }
                for (Direction side : info.getSidesForData(dataType)) {
                    if (type == TransmissionType.ITEM && slotInfo instanceof InventorySlotInfo slots) {
                        fillItems(slots, side);
                    } else if (type == TransmissionType.FLUID && slotInfo instanceof FluidSlotInfo tanks) {
                        fillFluids(tanks, side);
                    }
                }
            }
        }
    }

    private void fillItems(InventorySlotInfo targets, Direction side) {
        BlockEntity neighbour = level.getBlockEntity(machinePos.relative(side));
        if (neighbour == null) {
            return;
        }
        IItemHandler source = neighbour.getCapability(ForgeCapabilities.ITEM_HANDLER, side.getOpposite())
                .resolve().orElse(null);
        if (source == null) {
            return;
        }
        for (int i = 0; i < source.getSlots(); i++) {
            ItemStack available = source.extractItem(i, Integer.MAX_VALUE, true);
            if (available.isEmpty()) {
                continue;
            }
            ItemStack remaining = available;
            for (IInventorySlot slot : targets.getSlots()) {
                if (remaining.isEmpty()) {
                    break;
                }
                remaining = slot.insertItem(remaining, Action.EXECUTE, AutomationType.EXTERNAL);
            }
            int moved = available.getCount() - remaining.getCount();
            if (moved > 0) {
                source.extractItem(i, moved, false);
            }
        }
    }

    private void fillFluids(FluidSlotInfo targets, Direction side) {
        BlockEntity neighbour = level.getBlockEntity(machinePos.relative(side));
        if (neighbour == null) {
            return;
        }
        IFluidHandler source = neighbour.getCapability(ForgeCapabilities.FLUID_HANDLER, side.getOpposite())
                .resolve().orElse(null);
        if (source == null) {
            return;
        }
        for (int i = 0; i < source.getTanks(); i++) {
            FluidStack available = source.drain(source.getTankCapacity(i), IFluidHandler.FluidAction.SIMULATE);
            if (available == null || available.isEmpty()) {
                continue;
            }
            int remaining = available.getAmount();
            for (IExtendedFluidTank tank : targets.getTanks()) {
                if (remaining <= 0) {
                    break;
                }
                FluidStack offered = new FluidStack(available.getFluid(), remaining);
                FluidStack rest = tank.insert(offered, Action.EXECUTE, AutomationType.EXTERNAL);
                remaining = rest == null ? 0 : rest.getAmount();
            }
            int moved = available.getAmount() - remaining;
            if (moved > 0) {
                source.drain(new FluidStack(available.getFluid(), moved), IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }
}
