# AGENTS.md — mek_thermal_io（1.20.1 / Forge 47 线）

> 工作区总规则见 `D:\MC_mod\AGENTS.md`。本文件是 **1.20.1 分支**的硬约束；1.21.1 线在 `main`。
> 分支布局：`main` = 1.21.1 / NeoForge 21.1.x；`1.20.1` = Forge 47.4.20。两者只在同名前缀的类上共享设计，代码不共享。

## 1. 身份

| 项 | 值 |
|---|---|
| modid / 包名 | `mek_thermal_io` / `com.cheesexiaolv.mekthermalio` |
| MC / loader | **1.20.1 / Forge 47.4.20**（与实机 `eem3.0.0p4`、`extraordinary_energy_modern` 一致） |
| 工具链 | ForgeGradle 6.0.54 / Gradle 8.8 / JDK 17 / official mappings |
| Mekanism | **10.4.16.80**（`[10.4.16,)`），`compileOnly` + `runtimeOnly` 都走 `fg.deobf(...)` |
| MixinExtras | Forge 47 **不内置** ⇒ `compileOnly mixinextras-common` + `implementation mixinextras-forge` + `jarJar` 内嵌（交付物用 `-all.jar`） |

## 2. 构建与运行

```bash
# 在本 worktree（projects\_worktrees\mek_thermal_io-1.20.1）
gradlew.bat build          # 产物 build/libs/<name>-all.jar（含 jarJar 内嵌的 MixinExtras）
gradlew.bat runServer      # 需 run/eula.txt（已建）
gradlew.bat runClient
```

- **交付时用 `-all.jar`**（普通 jar 不含内嵌依赖），并重命名为 `mek_thermal_io-1.20.1-<ver>.jar`。
- `mixin.env.remapRefMap` 的 `refMapRemappingFile` 指向 `build/createSrgToMcp/output.srg`（`runServer` 会自动生成）。
- dev 里 `Reference map 'mek_thermal_io.refmap.json' could not be read` 是正常提示（refmap 只用于生产）。

## 3. Mekanism 10.4 的 API 差异（与 1.21.1 线对照）

| 能力 | 1.21.1 / 10.7 | 1.20.1 / 10.4（本分支实现） |
|---|---|---|
| 弹出组件 | `outputItems(Direction, ConfigInfo)`，`BlockCapabilityCache` | `outputItems(ConfigInfo)`，目标用 `WorldUtils.getTileEntity` + `TileTransitRequest#addToInventory` / 运输机 `insert` |
| 面集合 | `getSidesForData(info, facing, type)` | `info.getSidesForData(dataType)` |
| 流体/化学品 emit | `emit(Collection, tank, rate)` | `emit(Set<Direction>, tank, tile, rate)`，rate 参数 index=3 |
| 升级枚举 | 有 `CODEC/BY_ID/STREAM_CODEC`，序列化按 ordinal + codec | **没有 codec**：`byIndexStatic` 用私有 `UPGRADES` 数组，`valueOf` 用 `$VALUES` ⇒ 追加时**两个数组都要补** |
| 升级物品映射 | `UpgradeUtils#getItem` | `UpgradeUtils#getStack(Upgrade[, int])` 的穷尽 switch ⇒ HEAD 注入我们的常量 |
| 配置 | NeoForge `ModConfigSpec` + `ModContainer` | `ForgeConfigSpec` + `ModLoadingContext.get().registerConfig` |
| 注册 | `DeferredRegister.Items` / `DeferredItem` | `DeferredRegister<Item>` + `ForgeRegistries.ITEMS` + `RegistryObject` |
| 能力 | NeoForge `Capabilities.*` + `BlockCapabilityCache` | Forge `ForgeCapabilities.*`（`LazyOptional`），化学品另走 Mekanism `Capabilities.GAS_HANDLER` 等 |

**升级枚举追加的两处数组**（`mixin/UpgradeMixin`）：`$VALUES`（`Enum.valueOf`/`values()` 用）与 `UPGRADES`（`byIndexStatic` 用）必须同时补，否则 `valueOf` 报 `No enum constant`，或按 ordinal 反查绕到别的升级上。

## 4. 当前功能覆盖（1.20.1 线）

| 功能 | 状态 |
|---|---|
| 按运行周期触发的物品全量弹出（覆盖原版，多趟推空） | ✅ 已实现，`runServer` 启动通过 |
| 流体弹出放开限速 | ✅ 已实现 |
| 化学品弹出放开限速 | ✅ 已实现（`ChemicalUtil.emit` rate） |
| 抽入升级（真 `Upgrade` 常量、原生槽/GUI/卸载） | ✅ 已实现 |
| 抽入：物品 / 流体 | ✅ 已实现 |
| 抽入：化学品（gas 等） | ❌ 未实现（10.4 capability 与 1.21.1 不同，待补） |
| 周期检测：`CachedRecipe`（普通机器 + 工厂） | ✅ 已实现 |
| 周期检测：公式装配机 / 矿石词典机 | ❌ 未实现（退化到待机 1 次/秒节奏） |
| 创造标签页放入「抽入升级」 | ❌ 未实现（当前只能通过配方/JEI 获得） |
| 配置（空闲间隔 / 弹出总开关 / 单格上限） | ✅ 已实现 |

## 5. 不要在 1.20.1 线做的事

- 不要照搬 1.21.1 的 `BlockCapabilityCache` / `DeferredRegister.Items` / `ModConfigSpec`（不存在）。
- 不要给 `UpgradeUtils#getStack` 的穷尽 switch 加东西——只能 HEAD 注入。
- 交付不要用不带 `-all` 的 jar。
