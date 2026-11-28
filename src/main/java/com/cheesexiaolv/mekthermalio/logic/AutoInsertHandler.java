package com.cheesexiaolv.mekthermalio.logic;

import com.cheesexiaolv.mekthermalio.MekThermalIo;
import com.cheesexiaolv.mekthermalio.registry.ModUpgrades;
import java.util.AbstractSet;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.capabilities.IMultiTypeCapability;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.component.TileComponentUpgrade;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.ChemicalSlotInfo;
import mekanism.common.tile.component.config.slot.FluidSlotInfo;
import mekanism.common.tile.component.config.slot.ISlotInfo;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.interfaces.ISideConfiguration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;

public final class AutoInsertHandler {

    private static final List<TransmissionType> PULL_TYPES = List.of(
            TransmissionType.ITEM, TransmissionType.FLUID, TransmissionType.CHEMICAL);
    private static final List<DataType> INPUT_TYPES = List.of(DataType.INPUT, DataType.INPUT_1, DataType.INPUT_2);

    private final ServerLevel level;
    private final BlockPos machinePos;
    private final Map<Direction, BlockCapabilityCache<IItemHandler, Direction>> itemSources = new EnumMap<>(Direction.class);
    private final Map<Direction, BlockCapabilityCache<IFluidHandler, Direction>> fluidSources = new EnumMap<>(Direction.class);
    private final Map<Direction, BlockCapabilityCache<IChemicalHandler, Direction>> chemicalSources = new EnumMap<>(Direction.class);

    public AutoInsertHandler(ServerLevel level, BlockPos machinePos) {
        this.level = level;
        this.machinePos = machinePos.immutable();
    }

    public static boolean hasUpgrade(TileEntityMekanism tile) {
        TileComponentUpgrade upgrades = tile.getComponent();
        return upgrades != null && upgrades.isUpgradeInstalled(ModUpgrades.INSERTION);
    }

    public static Set<Upgrade> withInsertionSupport(ISideConfiguration machine, Set<Upgrade> original) {
        // The upgrade component captures the set before subclasses finish setting up their sides and slots.
        return new AbstractSet<>() {
            private boolean hasInsertionSupport() {
                TileComponentConfig config = machine.getConfig();
                if (config != null) {
                    for (TransmissionType type : PULL_TYPES) {
                        ConfigInfo info = config.getConfig(type);
                        if (info != null) {
                            for (DataType input : INPUT_TYPES) {
                                if (!getInputContainers(info.getSlotInfo(input)).isEmpty()) {
                                    return true;
                                }
                            }
                        }
                    }
                }
                return false;
            }

            @Override
            public boolean contains(Object upgrade) {
                return original.contains(upgrade) || upgrade == ModUpgrades.INSERTION && hasInsertionSupport();
            }

            @Override
            public Iterator<Upgrade> iterator() {
                Stream<Upgrade> upgrades = original.stream();
                if (hasInsertionSupport() && !original.contains(ModUpgrades.INSERTION)) {
                    upgrades = Stream.concat(upgrades, Stream.of(ModUpgrades.INSERTION));
                }
                return upgrades.iterator();
            }

            @Override
            public int size() {
                return original.size() + (hasInsertionSupport() && !original.contains(ModUpgrades.INSERTION) ? 1 : 0);
            }
        };
    }

    private static List<?> getInputContainers(ISlotInfo info) {
        if (info == null || !info.canInput()) {
            return List.of();
        }
        return switch (info) {
            case InventorySlotInfo slots -> slots.getSlots();
            case FluidSlotInfo slots -> slots.getTanks();
            case ChemicalSlotInfo slots -> slots.getTanks();
            default -> List.of();
        };
    }

    private static boolean isInputContainer(ConfigInfo config, Object target) {
        for (DataType input : INPUT_TYPES) {
            if (getInputContainers(config.getSlotInfo(input)).contains(target)) {
                return true;
            }
        }
        return false;
    }

    public void pull(TileEntityMekanism tile) {
        if (!(tile instanceof ISideConfiguration machine) || machine.getConfig() == null) {
            return;
        }
        Direction facing = machine.getDirection();
        TileComponentConfig config = machine.getConfig();
        for (TransmissionType type : PULL_TYPES) {
            ConfigInfo info = config.getConfig(type);
            if (info != null) {
                pullFromSides(info, facing);
            }
        }
    }

    private void pullFromSides(ConfigInfo config, Direction facing) {
        for (Map.Entry<RelativeSide, DataType> entry : config.getSideConfig()) {
            DataType mode = entry.getValue();
            if (!INPUT_TYPES.contains(mode) && mode != DataType.INPUT_OUTPUT) {
                continue;
            }
            Direction side = entry.getKey().getDirection(facing);
            for (Object target : getInputContainers(config.getSlotInfo(mode))) {
                // The combined mode also exposes outputs. Only pull into containers registered as inputs.
                if (mode == DataType.INPUT_OUTPUT && !isInputContainer(config, target)) {
                    continue;
                }
                switch (target) {
                    case IInventorySlot slot when slot.isEmpty() || slot.getCount() < slot.getLimit(slot.getStack()) -> {
                        IItemHandler source = getSource(itemSources, Capabilities.ITEM, side);
                        if (source != null) {
                            fillSlot(slot, source, machinePos.relative(side));
                        }
                    }
                    case IExtendedFluidTank tank when tank.getNeeded() > 0 -> {
                        IFluidHandler source = getSource(fluidSources, Capabilities.FLUID, side);
                        if (source != null) {
                            fillFluidTank(tank, source);
                        }
                    }
                    case IChemicalTank tank when tank.getNeeded() > 0 -> {
                        IChemicalHandler source = getSource(chemicalSources, Capabilities.CHEMICAL, side);
                        if (source != null) {
                            fillChemicalTank(tank, source);
                        }
                    }
                    default -> {
                    }
                }
            }
        }
    }

    private <H> H getSource(Map<Direction, BlockCapabilityCache<H, Direction>> caches,
            IMultiTypeCapability<H, ?> capability, Direction side) {
        return caches.computeIfAbsent(side, direction -> capability.createCache(
                level, machinePos.relative(direction), direction.getOpposite())).getCapability();
    }

    private void fillFluidTank(IExtendedFluidTank target, IFluidHandler source) {
        for (int tank = 0; tank < source.getTanks() && target.getNeeded() > 0; tank++) {
            FluidStack contained = source.getFluidInTank(tank);
            if (contained.isEmpty()) {
                continue;
            }
            FluidStack offered = source.drain(contained.copyWithAmount(target.getNeeded()), FluidAction.SIMULATE);
            if (!offered.isEmpty()) {
                int accepted = offered.getAmount() - target.insert(offered, Action.SIMULATE, AutomationType.EXTERNAL).getAmount();
                if (accepted > 0) {
                    FluidStack extracted = source.drain(offered.copyWithAmount(accepted), FluidAction.EXECUTE);
                    FluidStack rest = target.insert(extracted, Action.EXECUTE, AutomationType.EXTERNAL);
                    if (!rest.isEmpty() && source.fill(rest, FluidAction.EXECUTE) != rest.getAmount()) {
                        MekThermalIo.LOGGER.warn("Fluid handler could not take back a rejected pull at {}", machinePos);
                    }
                }
            }
        }
    }

    private void fillChemicalTank(IChemicalTank target, IChemicalHandler source) {
        for (int tank = 0; tank < source.getChemicalTanks() && target.getNeeded() > 0; tank++) {
            ChemicalStack contained = source.getChemicalInTank(tank);
            if (contained.isEmpty()) {
                continue;
            }
            ChemicalStack offered = source.extractChemical(contained.copyWithAmount(target.getNeeded()), Action.SIMULATE);
            if (!offered.isEmpty()) {
                long accepted = offered.getAmount() - target.insert(offered, Action.SIMULATE, AutomationType.EXTERNAL).getAmount();
                if (accepted > 0) {
                    ChemicalStack extracted = source.extractChemical(offered.copyWithAmount(accepted), Action.EXECUTE);
                    ChemicalStack rest = target.insert(extracted, Action.EXECUTE, AutomationType.EXTERNAL);
                    if (!rest.isEmpty() && !source.insertChemical(rest, Action.EXECUTE).isEmpty()) {
                        MekThermalIo.LOGGER.warn("Chemical handler could not take back a rejected pull at {}", machinePos);
                    }
                }
            }
        }
    }

    private void fillSlot(IInventorySlot target, IItemHandler source, BlockPos sourcePos) {
        for (int sourceSlot = 0; sourceSlot < source.getSlots(); sourceSlot++) {
            while (target.isEmpty() || target.getCount() < target.getLimit(target.getStack())) {
                ItemStack offered = source.extractItem(sourceSlot, Integer.MAX_VALUE, true);
                if (offered.isEmpty()) {
                    break;
                }
                int accepted = offered.getCount() - target.insertItem(offered, Action.SIMULATE, AutomationType.INTERNAL).getCount();
                if (accepted <= 0) {
                    break;
                }
                ItemStack extracted = source.extractItem(sourceSlot, accepted, false);
                if (extracted.isEmpty()) {
                    break;
                }
                ItemStack remainder = target.insertItem(extracted, Action.EXECUTE, AutomationType.INTERNAL);
                if (!remainder.isEmpty()) {
                    // A handler can change what it offers between simulation and extraction.
                    ItemStack returned = source.insertItem(sourceSlot, remainder, false);
                    if (!returned.isEmpty()) {
                        Containers.dropItemStack(level, sourcePos.getX() + 0.5, sourcePos.getY() + 0.5,
                                sourcePos.getZ() + 0.5, returned);
                    }
                    break;
                }
            }
        }
    }
}
