# 验证记录

> 每轮改完追加一节；结论必须能对上日志/产物路径。`--` 表示尚未验证。

## Round 5 — 每 tick 至多 1 轮 IO（2026-11-28，lead）

| 项 | 结果 | 证据 |
|---|---|---|
| `transfersDue()` 加工中封顶 1 轮 | ✅ | `MachineIoCycle:65`，`completedCycles > 0 ? 1 : 0`；待机仍 20 t 1 轮 |
| 量不受限 | ✅ | 单轮本身全量（物品推空 / 流体化学品按罐内量 / 抽入灌满），`gradlew build` 通过、`runServer` `Done (5.488s)` |

## Round 9 — dev 加装 Mekanism 生态兼容套装（2026-12-01，lead）

| 项 | 结果 | 证据 |
|---|---|---|
| MekanismEmpowered 21.1-1.2.2（+Core） | ✅ 已装并启动 | 两个 jar 进 `libs/`；`runServer` Mod List 含 `Mekanism: Empowered 21.1-1.2.2` / `Mekanism: Empowered Core 21.1-1.2.2`，`Done (9.223s)` |
| 其 mixin 告警 | ⚠️ 可忽略 | 缺失的都是可选集成类（`com.jerry.mekextras.*`、`io.github.masyumero.emextras.*`、`com.jerry.mekaf.*`、`com.fxd927.mekanismelements.*`），无 `MixinApplyError` |
| EvolvedMekanism 1.21.1-1.3.0-fix3 | ❌ 未装 | 需要 `igleelib`；Modrinth 上 1.21.1 的 igleelib 1.2.7 实为 **Forge 47 元数据**，NeoForge 21.1 拒载（`is for Minecraft Forge or an older version of NeoForge`） |
| EvolvedMekanismExtras | ❌ 未装 | 无 1.21.1 Release / Modrinth 产物，仅 `neoforge1.21.1` 源码分支 |
| 顺带修复 | ✅ | `build/libs` 里残留的 0.1.0 jar 会被 dev 运行时同时加载（启动报 `mek_thermal_io (version 0.1.0 -> 0.2.0)`）；删除后告警消失 |



## Round 8 — 配置系统 / 依赖区间 / README 精简 / 部署 AQS 0.3.1（2026-11-28，lead）

| 项 | 结果 | 证据 |
|---|---|---|
| 配置注册 | ✅ | `ModConfig`（`ModConfigSpec`，COMMON）在 `@Mod` 构造器 `modContainer.registerConfig` 注册；`runServer` 后生成 `run/config/mek_thermal_io-common.toml`，三项键与默认值正确（`idleIntervalTicks=20` / `thermalEjectEnabled=true` / `ejectPerSlotLimit=0`） |
| 配置读取安全 | ✅ | `ModConfig` 三个静态 getter 在 `SPEC.isLoaded()` 为假时回退默认值，避免 mixin 早于配置加载时抛异常 |
| `thermalEjectEnabled` 与抽入 | ✅ 不冲突 | 该开关只 gate eject 侧 4 个注入点；抽入走 `TileEntityMekanismMixin` + `AutoInsertHandler`，只读 `idleIntervalTicks` |
| 依赖区间 | ✅ | `mekanism_version_range` `[10.7.19,10.7.20)` → `[10.7.19,10.8)`；jar 内 `neoforge.mods.toml` 实测为 `[10.7.19,10.8)` |
| 构建 | ✅ | `gradlew build` 通过（`processResources` 需 `--rerun-tasks` 才会重新展开 gradle.properties） |
| README | ✅ | 重写：删除 dev 环境/本地路径/工具说明，保留 作用·配置·实现·优点·局限·兼容性·构建·许可 |
| 部署 AQS 0.3.1 | ✅ | `mek_thermal_io-1.21.1-0.2.0.jar`（37.6 KB）已放入 `AQS 0.3.1\mods\`；该实例 NeoForge 21.1.264 / Mekanism 10.7.19.85，均落在依赖区间内 |
| 游戏内（0.3.1） | -- | 需实机启动验证（模组加载、配置生效、升级与 IO 行为） |



## Round 7 — dev 环境加 Observable（实机延迟可视化）（2026-11-28，lead）

| 项 | 结果 | 证据 |
|---|---|---|
| 依赖链 | ✅ | Observable 5.4.4 需要 Architectury `[8,)` + Kotlin（Kotlin 编译产物）⇒ 一起放 `libs/`：`observable-5.4.4` / `architectury-13.0.11-neoforge` / `kotlinforforge-5.12.0-all` |
| 首次失败 | ⚠️ | 只加 observable+architectury 时启动崩 `NoClassDefFoundError: kotlin/enums/EnumEntriesKt`（Observable 是 Kotlin 写的） |
| 修复后 | ✅ | `runServer` Mod List 含 `Observable 5.4.4` / `Architectury 13.0.11` / `Kotlin For Forge 5.12.0`，`Done (5.292s)!`，日志 `[Observable/] Registered thread Server thread` |
| 使用 | -- | 需 `runClient` 里绑定键位 `Observable → Show profiler screen`，GUI 内开 `Overlay` 与 `Settings` |

## Round 6 — 修复"每轮每格只弹 64"（2026-11-28，lead）

| 项 | 结果 | 证据 |
|---|---|---|
| 根因 | ✅ | `BasicInventorySlot#extractItem` 按 `IItemHandler` 契约把单次返回值夹到 `getMaxStackSize()`（64）；`InventoryUtils.getEjectItemMap` 也用它做模拟 ⇒ 一次请求最多带 64/格，旧实现的 `while (!request.isEmpty())` 在 64 搬完后即结束，槽内剩余要等下一轮 |
| 修法 | ✅ | `TileComponentEjectorMixin#mek_thermal_io$ejectToSide` 改为「重建请求的多趟循环」：每趟重新模拟剩余量，直到请求为空或目标拒收；`MEK_THERMAL_IO_MAX_PASSES_PER_SIDE = 512` 防呆 |
| 构建 | ✅ | `gradlew build` 通过 |
| 游戏内 | -- | 待机时一轮应能把整格（>64）一次弹空；需实机复验 |



## Round 4 — dev 环境加 spark（2026-11-28，lead）

| 项 | 结果 | 证据 |
|---|---|---|
| spark 选版 | ✅ | 实机 AQS = `spark-1.10.124-neoforge.jar`；Modrinth 同版本存在，但本机代理（127.0.0.1:7897）此刻拒绝连接，maven 解析失败 ⇒ 改走 `libs/` 实机 jar |
| 加载 | ✅ | `runServer` Mod List 含 `spark 1.10.124 (spark)`；日志 `Starting background profiler...`；`Done (5.684s)!` |
| 引擎提示 | ⚠️ | `The async-profiler engine is not supported for your os/arch (windows11/amd64), so the built-in Java engine will be used` —— spark 在 Windows 上的正常降级，采样精度略低，不影响 `/spark profiler` |

## Round 3 — 删掉 8→16 机制 + README 对齐（2026-11-28，lead）

| 项 | 结果 | 证据 |
|---|---|---|
| 删除 `TileComponentUpgradeMixin` | ✅ | 文件删除；`mek_thermal_io.mixins.json` 与 `MixinSelfCheck.MIXIN_TARGETS` 同步移除；`docs/design.md §4.4` 改为"不介入"并保留"为什么不改 getMax"的经验 |
| `gradlew build` | ✅ | `BUILD SUCCESSFUL in 3s` |
| 启动期注入 | ✅ | `runServer`：7 条 `mixin target ok:`（`TileComponentEjector` / `Upgrade` / `UpgradeUtils` / `TileEntityMekanism` / `CachedRecipe` / `TileEntityFormulaicAssemblicator` / `TileEntityOredictionificator`），`Done (4.238s)!` |
| README 功能描述 | ✅ | 改为"每运行周期一次（随速度升级缩短）+ 未运行 1 秒一次 + 适配物品/流体/化学品 + 尽可能弹空"、"抽入升级按常规 Mek 升级实现"、"不介入原版升级上限" |

### 本轮核对：描述 vs 代码

| 描述 | 代码落点 | 结论 |
|---|---|---|
| 每个运行周期弹/抽一次，不是每 tick | `MachineIoCycle#transfersDue`（加工中=完成次数，空闲=每 20 tick 1 次）+ `TileComponentEjectorMixin#mek_thermal_io$deferUntilAfterProcessing` 压制原每 tick | ✅ 相符 |
| 未运行时每秒尝试一次 | `MachineIoCycle#transfersDue` 的 `idleTicks`（`SharedConstants.TICKS_PER_SECOND`） | ✅ 相符 |
| 加速后周期随之缩短 | 周期来自 `CachedRecipe` 完成回调（配方实际 tick），不是固定 200t | ✅ 相符 |
| 适配物品/流体/化学品 | `mek_thermal_io$isTimedType`（ITEM/FLUID/CHEMICAL）+ `AutoInsertHandler.PULL_TYPES` | ✅ 相符 |
| 尽可能弹空，至少本次产出 | 物品 `while (!request.isEmpty())`；流体/化学品 `@ModifyArg` 把 rate 换成罐内实际量 | ✅ 相符 |
| 抽入升级符合常规 Mek 升级 | `UpgradeMixin` 追加真实 `Upgrade` 常量 + `ItemInsertUpgrade extends ItemUpgrade` + `UpgradeUtilsMixin#getItem` + `getSupportedUpgrade` 动态支持 | ✅ 相符 |
| 不介入原版升级上限 | 无相关 mixin | ✅ 相符 |

## Round 2 — dev 运行环境对齐实机（2026-11-28，lead）

| 项 | 结果 | 证据 |
|---|---|---|
| 新增 dev mod | ✅ | `runServer` Mod List：`IMBlocker 5.6.2.1` / `Jade 15.10.6+neoforge` / `Just Enough Items 19.57.0.450` / `Mekanism: Generators 10.7.19` / `Mekanism: MoreMachine 1.4.2 (mekmm)` / `MekanismExtras 1.4.2 (mekanism_extras)`，与本模组、Mekanism 同载，`Done (6.715s)!` |
| JEI | ✅ maven | `mezz.jei:jei-1.21.1-neoforge:19.57.0.450`（maven.blamejared.com） |
| Jade | ✅ maven | `maven.modrinth:jade:15.10.6+neoforge` |
| mekmm | ✅ maven | `maven.modrinth:mekanismmoremachine:1.21.1-1.4.2` |
| MekanismExtras | ✅ libs | 无公开 maven，用实机 jar `libs/mekanism_extras-1.21.1-1.4.2.jar`（sha256 见 libs/README.txt） |
| IMBlocker | ✅ libs | Modrinth 同版本号下 fabric/neoforge 两个文件，maven 会拿成 fabric（首轮日志 `is a Fabric mod and cannot be loaded`）⇒ 改用 `libs/IMBlocker-5.6.2.1-neoforge+1.20.6-1.21.8.jar` |
| MekanismGenerators | ✅ libs | extras 的 mixin 目标含 generators 类（缺失时 `@Mixin target … TurbineChemicalTank was not found` + `NoClassDefFoundError: ReactorInventorySlot`），补 `libs/MekanismGenerators-1.21.1-10.7.19.85.jar` |
| 残留噪声 | ⚠️ | `mekanism_extras` 4 条 loot table 报 `Unknown registry key: …absolute_chemical_infusing_factory`（该类工厂档位要 Evolved Mekanism 才注册；实机 AQS 也没装）。不影响启动，需要消掉再加 `evolvedmekanism` |

## Round 1 — 原版升级上限 16 张（2026-11-28，lead）→ **已撤销**

| 项 | 结果 | 说明 |
|---|---|---|
| 8 → 16 张 | ⛔ 已删除 | 用户裁定：这属于整合包的平衡决策，本模组不应内置。`TileComponentUpgradeMixin` 删除，`mixins.json` 与 `MixinSelfCheck` 同步移除 |
| 撤销后构建 | ✅ | 见 Round 3 |

## Round 0 — 骨架与管线（2026-11-25，lead）

| 项 | 结果 | 证据 |
|---|---|---|
| `gradlew build` | ✅ | `BUILD SUCCESSFUL`，产物 `build/libs/mek_thermal_io-1.21.1-0.1.0.jar`（3439 B） |
| jar 内容 | ✅ | `META-INF/neoforge.mods.toml`（modId=`mek_thermal_io`，mekanism 依赖 `[10.7.19,10.7.20)`，`[[mixins]]`）+ `mek_thermal_io.mixins.json` + 两个 class |
| Mekanism 依赖装配 | ✅ | modmaven `mekanism:Mekanism:1.21.1-10.7.19.85` 解析成功（compileOnly + runtimeOnly） |
| mod 与 Mekanism 同载（runServer） | ✅ | Mod List：`Mek Thermal IO 0.1.0 (mek_thermal_io)` / `Mekanism 10.7.19 (mekanism)` / NeoForge 21.1.265 |
| Mixin 子系统 | ✅ | Mixin 0.8.7，`MixinExtras 0.5.5` 可用（⇒ 可用 `@WrapOperation`） |
| mixin 注入点命中 | ✅ | 启动日志 `mixin target ok:` 三条（`TileComponentEjector` / `UpgradeInventorySlot` / `TileEntityMekanism`），`@Inject(method="tickServer")` 无 `MixinApplyError` |
| 服务器启动 | ✅ | `Done (3.777s)!`，无 crash-report |
| 实机 AQS 0.2.6 | -- | 等有功能版本后再测 |
| 游戏内行为（弹出/抽入） | -- | 骨架无行为，等 codex 实现 |

### 复现命令

```bash
# 项目根
./gradlew build
./gradlew runServer      # 首次会生成 run/，需 run/eula.txt 写 eula=true（已建）
```

日志里应出现：

```
mixin target ok: mekanism.common.tile.component.TileComponentEjector
mixin target ok: mekanism.common.inventory.slot.UpgradeInventorySlot
mixin target ok: mekanism.common.tile.base.TileEntityMekanism
```
