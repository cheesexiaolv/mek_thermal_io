package com.cheesexiaolv.mekthermalio.logic;

import com.cheesexiaolv.mekthermalio.config.ModConfig;
import java.util.ArrayList;
import java.util.List;
import mekanism.common.tile.base.TileEntityMekanism;

public final class MachineIoCycle {

    private static final ThreadLocal<MachineIoCycle> CURRENT = new ThreadLocal<>();

    private final TileEntityMekanism tile;
    private final List<CycleEjector> ejectors = new ArrayList<>(1);
    private int idleTicks;
    private boolean processing;
    private int completedCycles;

    public MachineIoCycle(TileEntityMekanism tile) {
        this.tile = tile;
    }

    public MachineIoCycle beginTick() {
        processing = false;
        completedCycles = 0;
        ejectors.clear();
        MachineIoCycle previous = CURRENT.get();
        CURRENT.set(this);
        return previous;
    }

    public static void restore(MachineIoCycle previous) {
        if (previous == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(previous);
        }
    }

    public static void recordProcessing() {
        MachineIoCycle current = CURRENT.get();
        if (current != null) {
            current.processing = true;
        }
    }

    public static void recordCompletion() {
        MachineIoCycle current = CURRENT.get();
        if (current != null) {
            current.processing = true;
            current.completedCycles++;
        }
    }

    public static boolean deferEjection(TileEntityMekanism tile, CycleEjector ejector) {
        MachineIoCycle current = CURRENT.get();
        if (current == null || current.tile != tile) {
            return false;
        }
        if (!current.ejectors.contains(ejector)) {
            current.ejectors.add(ejector);
        }
        return true;
    }

    /**
     * 本 tick 应该执行几轮 IO。
     *
     * <ul>
     *   <li>加工中：本 tick 只要完成过加工就执行 <b>1 轮</b>（不是按完成次数放大）——
     *       单轮的弹出/抽入本身就是全量操作（输出槽推空、流体/化学品按罐内实际量发出、
     *       输入容器灌满），所以 1 轮已经覆盖本 tick 的全部产出，多轮只是重复扫描。</li>
     *   <li>待机：每 {@code idleIntervalTicks}（默认 20 t = 1 s，见 {@code ModConfig}）1 轮，
     *       使待机开销比运行时低一个数量级。</li>
     * </ul>
     */
    public int transfersDue() {
        if (processing) {
            idleTicks = 0;
            return completedCycles > 0 ? 1 : 0;
        }
        if (++idleTicks >= ModConfig.idleIntervalTicks()) {
            idleTicks = 0;
            return 1;
        }
        return 0;
    }

    public void eject() {
        for (CycleEjector ejector : ejectors) {
            ejector.mek_thermal_io$ejectCycle();
        }
    }

    public interface CycleEjector {

        void mek_thermal_io$ejectCycle();
    }
}
