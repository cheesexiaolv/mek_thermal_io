package com.cheesexiaolv.mekthermalio.mixin;

import mekanism.common.tile.component.TileComponentEjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 管线占位：只证明 mixin 能命中 Mekanism 的自动输出组件。
 * 真正的 Thermal 式输出替换由 codex 在 PLAN.md 第 2 步实现。
 *
 * <p>目标方法（10.7.19.85，已核对源码）：
 * {@code TileComponentEjector#tickServer()} 每 tick 遍历已配置的传输类型，
 * 逐个调 {@code eject(type, facing, info)}。
 */
@Mixin(value = TileComponentEjector.class, remap = false)
public class TileComponentEjectorMixin {

    @Inject(method = "tickServer", at = @At("HEAD"), require = 1, remap = false)
    private void mek_thermal_io$beforeTickServer(CallbackInfo ci) {
        // 占位，无行为。
    }
}
