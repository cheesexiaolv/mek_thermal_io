# Mek Thermal IO

> 本模组主要由 **DeepSeek Flash** 与 **ChatGPT Sol** 完成；构建、实机验证与仓库维护由 cheesexiaolv 负责。

把 **Mekanism 机器的抽入 / 弹出**改成 **Thermal 系列（Thermal Expansion）那种"按生产节奏、全量进出"的手感**的 NeoForge 模组。

Mekanism 原版的问题很具体：机器**根本没有主动抽入**（要外接管道），而弹出是固定 10 tick 一次、受 config 速率限制的全量推送。这个模组把这两件事都换掉——**弹出覆盖原版**，**抽入变成一个可插拔的原生升级**。

| 项 | 值 |
|---|---|
| modid | `mek_thermal_io` |
| 显示名 | Mek Thermal IO |
| Minecraft | 1.21.1 |
| 平台 | NeoForge 21.1.x（实机 21.1.264，工程钉 21.1.265，需 Java 21） |
| 硬依赖 | Mekanism `[10.7.19,10.7.20)`（编译目标 10.7.19.85） |
| 客户端 | 可选。模组无客户端代码/无 GUI，服务端装即可 |
| 说明 | **不依赖 Thermal Series** —— Thermal 没有 1.21.1 版本（Modrinth 最高 1.20.1、仅 Forge）。"Thermal 式"只是行为参考 |

## 作用

### 1. 弹出（覆盖 Mekanism 原版）

- **输出面**仍由 Mekanism 自己的 side config（I/O 配置页）决定，**自动弹出开关**仍是 Mekanism 那个开关——不用重新学一套界面。
- **节奏按生产走**：机器完成一次加工 → 一轮 IO；**每 tick 至多一轮**，不按"这一 tick 完成了几次"放大。周期自然跟随实际耗时：200 t 的配方用速度升级压到 20 t，就是 20 t 一轮。
- **待机静默**：机器没在加工时，每 20 t（1 秒）才试一次。待机的扫描频率是运行时的 1/20。
- **每轮全量，不限量**：物品把输出槽推到推不动为止；流体/化学品按罐内实际存量整罐发出。所以 1 轮就覆盖本 tick 的全部产出，**不存在限速**（不再受 `fluidAutoEjectRate` / `chemicalAutoEjectRate` 影响）。
- **能量不动**：能量弹出完全保持 Mekanism 原版行为（刻意，避免改变整合包的电网预期）。

### 2. 抽入（新增「抽入升级」）

- 一个真正的 Mekanism 升级：注册成独立的 `Upgrade` 类型，走原生升级槽 / 升级 GUI / 原生安装与卸载逻辑，**随机器保存**，卸载时掉回物品。
- **装上即生效，取下即关**，不消耗。
- 从该机器配置的**输入面**拉料：物品 → 输入槽；流体 / 化学品 → 输入罐。每次灌到满为止。
- 与弹出共用同一套节奏（每运行周期一轮、待机 1 秒一轮），**因此不会在机器没干活时高频空转**。
- 无自有 GUI、无自有贴图（只有一个物品图标），完全复用 Mekanism 界面。

### 3. 什么都不改的部分

- 不改原版升级上限（速度/能量/化学品仍 8 张——那是整合包的平衡决定，不是模组该内置的）。
- 不改机器 GUI、不改 side config 语义、不改配方、不改能量传输。

## 实现

### 周期模型

```
每机器每 tick：
  beginTick()                       ← 打开周期窗口
  跑机器原本的 onUpdateServer()      ← 期间记录"在加工 / 完成了几次"
  transfersDue()                    ← 加工中且本 tick 完成过 → 1；待机 → 每 20 t 1
  eject() + pull()  × 该次数
```

周期状态由 `logic/MachineIoCycle` 保存（`processing` / `completedCycles` / 空闲计数），三个 mixin 负责填：

| Mixin | 目标 | 作用 |
|---|---|---|
| `TileEntityMekanismMixin` | `TileEntityMekanism#onUpdateServer()` 调用点（`@WrapOperation`） | 开窗 / 收尾，并驱动 eject + pull |
| `CachedRecipeMixin` | `CachedRecipe#process()` 内的 `useEnergy` / `finishProcessing` | 通用机器 + 工厂的"在加工/完成一次"信号 |
| `TileEntityFormulaicAssemblicatorMixin` | 公式装配机 | 同上（不走 CachedRecipe 的特例） |
| `TileEntityOredictionificatorMixin` | 矿石词典机 | 同上 |

### 弹出链路

| Mixin | 目标 | 作用 |
|---|---|---|
| `TileComponentEjectorMixin` | `TileComponentEjector#isEjecting`（`@WrapOperation`） | 把物品/流体/化学品的原版每 tick 弹出**压掉**，交给周期末统一处理（能量不在压制范围 ⇒ 保持原版） |
| 同上 | `#outputItems`（`@Inject` HEAD + cancel） | 自实现物品弹出：按输出面轮转、**多趟重建请求**直到推空 |
| 同上 | `#eject` 内 `ChemicalUtil.emit` / `FluidUtils.emit` 的 rate 实参（`@ModifyArg`） | 换成罐内实际量 ⇒ 整罐发，不限速 |

**为什么物品要多趟**：Mekanism 的 `BasicInventorySlot#extractItem` 按 `IItemHandler` 契约把单次返回值夹到 `getMaxStackSize()`（通常 64），而建请求用的 `InventoryUtils.getEjectItemMap` 也是靠它模拟。所以一次"请求"每格最多带 64；槽里堆得更多时必须重建请求再来一趟，否则就会出现"每轮每格只弹 64"。

### 抽入链路

| 组件 | 作用 |
|---|---|
| `mixin/UpgradeMixin` | 在 `mekanism.api.Upgrade.<clinit>` 尾部**追加一个真实枚举常量** `MEK_THERMAL_IO_INSERTION`（max 1），随后重建 `$VALUES` / `CODEC` / `BY_ID` / `STREAM_CODEC`。追加在原生常量之后 ⇒ 原有 7 个常量的 ordinal 不变，旧存档不串位 |
| `item/ItemInsertUpgrade` | `extends mekanism.common.item.ItemUpgrade`，`getUpgradeType` 返回上面的常量 ⇒ 升级槽校验、消耗、GUI 行、卸载全部走原版路径 |
| `mixin/UpgradeUtilsMixin` | `UpgradeUtils#getItem`：卸载/掉落时把该常量映射回 `mek_thermal_io:insert_upgrade` |
| `mixin/TileEntityMekanismMixin` | `#getSupportedUpgrade` 动态把该常量加入"支持列表"——仅当机器在物品/流体/化学品里确实有输入容器 |
| `logic/AutoInsertHandler` | 判定升级是否已装 → 按 `INPUT*` / `INPUT_OUTPUT` 面，从相邻 `IItemHandler` / `IFluidHandler` / `IChemicalHandler` 拉满输入容器；邻居能力按面 `BlockCapabilityCache` 缓存 |

### 启动期自检

`MixinSelfCheck` 在 `FMLCommonSetupEvent` 用 `Class.forName(..., false, ...)` 强制加载所有 mixin 目标类。注入点失配 / Mekanism 版本不匹配会在**启动阶段**抛错，而不是等到玩家放下机器才静默失效。

## 优点

1. **开销跟产出走，而不是跟时间走。** 没有加工就没有 IO；待机 1 次/秒。外部管道/运输机是"每 tick 都问一遍"，这套是"干完活才动"。
2. **单轮全量 ⇒ 不牺牲吞吐。** 限的是"每 tick 至多一轮"，不是"每轮至多多少"。所以既不会因为限速卡产线，也不会因为一 tick 完成多次而重复扫描。
3. **实测很轻。** 4 台机器（至尊熔炼工厂 + 灌注机 + 电解分离器 + 不跑配方的灌注工厂）跑 51.6 s 的 spark 采样：本模组 inclusive **84 ms（≈1.6 ms/秒，0.4 ms/秒/台）**，占 tick 实际工作量 **2.65%**。同一环境改前是 292 ms / 8.4%。
4. **零学习成本。** 面配置、自动弹出开关、升级 GUI、升级槽全是 Mekanism 原生的。
5. **抽入是"真升级"。** 能装能卸、随机器存档、和速度/能量升级并列显示，不需要额外的方块或工具。
6. **无客户端负担。** 没有自绘 GUI、没有贴图依赖，服务端装完就生效。
7. **与 Mekanism 附属共存**：实机环境（MekanismExtras / MoreMachine / Generators / Applied 系列等）跑过启动与游戏内验证。

## 局限与已知问题

1. **周期识别依赖 Mekanism 的加工路径。** 目前覆盖 `CachedRecipe`（普通机器 + 工厂）、公式装配机、矿石词典机。**其它模组机器**如果自己实现加工且不走这些路径，会退化成"待机 1 次/秒"——仍然能抽能弹，只是节奏不跟随配方。
2. **下游拒收时会多趟空跑。** 单轮内的多趟循环在"槽里堆很多 + 下游仓满"时会重复做无进展的模拟。可以再加"连续两趟无进展即停"，目前没加。
3. **"弹出过量"可能只是下游的行为。** 如果下游是"维持 N% 库存、其余丢弃"的容器（如可配置丢弃的储罐），它对任何输入都返回"全接受"，于是我们每周期照推、它照丢。模组侧没有依据判断"下游在丢东西"。
4. **硬依赖 Mekanism 内部实现**（`TileComponentEjector` / `Upgrade` / `CachedRecipe` 等），只保证 10.7.19.x。换 Mekanism 版本需要重新核对注入点；启动自检会先炸出来。
5. **枚举常量是运行时追加的。** 若别的模组也对 `Upgrade` 做追加，需注意执行顺序（本项目用 `order = 1100`、TAIL）。旧存档的 ordinal 兼容性是有意保留的。
6. **没有配置文件。** 节奏（每 tick 1 轮 / 待机 20 t）与"全量"策略是写死的；要调只能改代码。
7. **能量弹出不做改动**——想改能量速率的请用 Mekanism 自己的 config。
8. dev 环境里的 spark / Observable / JEI / Jade 等只是**开发期工具**，不会打进交付 jar（`libs/*.jar` 也不入库）。

## 构建与安装

```bash
./gradlew build        # 产物：build/libs/mek_thermal_io-1.21.1-<ver>.jar
```

- JDK 21；Gradle wrapper 9.2.1 + moddev 2.0.107。
- 依赖仓库：`mavenCentral()` + Mekanism 官方 `https://modmaven.dev/`。
- 本机若 `maven.neoforged.net` 不可达，加 `--offline`（NeoForge 21.1.265 已在缓存）。
- 开发期运行环境与 `libs/` 里第三方 jar 的来源、SHA-256 见 [`libs/README.txt`](libs/README.txt)。

安装：把 `mek_thermal_io-1.21.1-<ver>.jar` 丢进服务端（或客户端）`mods/`，同时需要 Mekanism 10.7.19.x。

## 文档

- [`docs/design.md`](docs/design.md)：Mekanism 10.7.19.85 内部结构核对（类/方法/行号）、实现方案、风险。
- [`docs/verify.md`](docs/verify.md)：逐轮验证记录（构建、启动注入自检、spark 采样对比）。
- [`AGENTS.md`](AGENTS.md)：本项目的硬规则（mixin 约束、构建、参考资料位置）。

## 许可

[LGPL-3.0](LICENSE)（与工作区其它模组一致）。可以自由使用、修改、随整合包分发；分发修改版时请同样以 LGPL-3.0 开源你的改动。
