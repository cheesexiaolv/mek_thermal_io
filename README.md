# Mek Thermal IO

> 本模组主要由 **DeepSeek Flash** 与 **ChatGPT Sol** 完成；构建、实机验证与仓库维护由 cheesexiaolv 负责。

把 **Mekanism 机器的抽入 / 弹出**改成 **Thermal 系列那种"按生产节奏、全量进出"** 的 NeoForge 模组。

Mekanism 原版机器**没有主动抽入**（要外接管道），弹出则是固定 10 tick 一次、受 config 速率限制。本模组把这两件事都换掉：**弹出覆盖原版**，**抽入变成一个可插拔的原生升级**。

| 项 | 值 |
|---|---|
| modid | `mek_thermal_io` |
| Minecraft | 1.21.1 |
| 平台 | NeoForge 21.1.x（需 Java 21） |
| 硬依赖 | Mekanism `[10.7.19,10.8)` |
| 客户端 | 可选，模组没有客户端代码，服务端装即可 |
| 不依赖 | Thermal Series（它没有 1.21.1 版本，"Thermal 式"只是行为参考） |

## 作用

### 1. 弹出（覆盖 Mekanism 原版）

- 输出面沿用 Mekanism 的 side config，自动弹出开关沿用 Mekanism 原本那个。
- **按运行周期触发**：机器完成一次加工 → 一轮 IO；每 tick 至多一轮，不按"这一 tick 完成了几次"放大。周期随速度自动缩短，200 t 的配方压到 20 t 就是 20 t 一轮。
- **待机静默**：没在加工时每 20 t（1 秒）才试一次，频率是运行时的 1/20。
- **每轮全量**：物品把输出槽推到推不动为止；流体 / 化学品按罐内实际存量整罐发出。一轮覆盖本 tick 的全部产出，不受 Mekanism 的弹出速率 config 限制。
- **能量不动**：能量弹出保持原版行为。

### 2. 抽入（新增「抽入升级」）

- 一个真正的 Mekanism 升级：独立 `Upgrade` 类型，走原生升级槽、升级界面、安装与卸载，随机器保存。
- 装上即从该机器配置的输入面拉料，取下即关，不消耗。
- 物品进输入槽，流体 / 化学品进输入罐，每次灌到满为止。
- 与弹出共用同一套节奏，因此不会在机器空闲时高频空转。
- 无自有 GUI、无自有贴图（仅一个物品图标），完全复用 Mekanism 界面。

### 3. 不改的部分

原版升级上限、机器 GUI、side config 语义、配方、能量传输。

## 配置

配置文件：`config/mek_thermal_io-common.toml`（服务端生效，改完重启或重载配置）。

| 键 | 默认 | 说明 |
|---|---|---|
| `idleIntervalTicks` | `20` | 待机时抽入/弹出的间隔（tick）。调大 = 更省性能，调小 = 空闲时补料更快 |
| `thermalEjectEnabled` | `true` | 是否用本模组的周期式全量弹出覆盖原版。关闭后恢复原版节奏，**抽入不受影响** |
| `ejectPerSlotLimit` | `0` | 每轮每个输出槽最多弹出的物品数，`0` = 不限。`>0` 时该面改走直连插入以精确按格限流 |

> 关闭 `thermalEjectEnabled` 与抽入**不冲突**：两者是独立路径——弹出开关只影响三个 eject 侧注入点，抽入由机器 tick 驱动、只受 `idleIntervalTicks` 影响。

## 实现

```
每机器每 tick：
  beginTick()                     ← 打开周期窗口
  跑机器原本的 onUpdateServer()    ← 期间记录「在加工 / 完成了几次」
  transfersDue()                  ← 加工中且本 tick 完成过 → 1；待机 → 每 idleIntervalTicks 一轮
  eject() + pull() × 该次数
```

| 组件 | 作用 |
|---|---|
| `MachineIoCycle` | 周期状态与节奏（加工中 / 待机 / 完成次数） |
| `TileEntityMekanismMixin` | 包住 `onUpdateServer()` 开窗收尾；把「抽入」常量动态加入机器的 supported-upgrade 集合 |
| `CachedRecipeMixin`、`TileEntityFormulaicAssemblicatorMixin`、`TileEntityOredictionificatorMixin` | 提供「在加工 / 完成一次」信号（普通机器、工厂、公式装配机、矿石词典机） |
| `TileComponentEjectorMixin` | 压掉原版每 tick 的弹出、自实现周期弹出（按面轮转、多趟推空）、放开流体/化学品 emit 速率 |
| `UpgradeMixin` | 在 `mekanism.api.Upgrade` 末尾追加真实枚举常量并重建 codec，原生 ordinal 不变 |
| `UpgradeUtilsMixin` | 卸载 / 掉落时把该常量映射回 `insert_upgrade` 物品 |
| `AutoInsertHandler` | 按输入面从相邻容器拉满输入槽 / 输入罐，邻居能力按面缓存 |
| `MixinSelfCheck` | 启动期强制加载所有 mixin 目标，注入点失配当场报错 |

物品弹出的多趟循环：Mekanism 的 `BasicInventorySlot#extractItem` 按 `IItemHandler` 契约把单次返回值夹到 `getMaxStackSize()`（通常是 64），而建弹出请求时也是靠它模拟。所以一次请求每格最多 64，槽里更多时必须重建请求再来一趟，否则会出现"每轮每格只弹 64"。

## 优点

1. **开销跟产出走**：没有加工就没有 IO，待机 1 次/秒；外部管道是每 tick 都要问一遍。
2. **限轮不限量**：每 tick 至多一轮，但一轮全量，所以不牺牲吞吐，也不重复扫描。
3. **实测很轻**：4 台机器 51.6 s 采样中本模组 inclusive 84 ms（约 1.6 ms/秒，0.4 ms/秒/台），占 tick 实际工作量 2.65%。
4. **零学习成本**：面配置、自动弹出开关、升级界面全是 Mekanism 原生的。
5. **抽入是真升级**：可装可卸、随机器存档、与其它升级并列显示。
6. **无客户端负担**：没有自绘 GUI 与贴图依赖，服务端装完生效。
7. **可与 Mekanism 附属共存**（MoreMachine、MekanismExtras、Generators 等实测同载）。

## 局限

1. **周期识别依赖 Mekanism 的加工路径**，目前覆盖 `CachedRecipe`、公式装配机、矿石词典机。第三方模组若自己实现加工且不走这些路径，会退化为"待机 1 次/秒"——仍能抽能弹，只是节奏不跟随配方。
2. **下游拒收时会多趟空跑**：槽里堆很多且下游仓满时，一轮内会重复做无进展的模拟。
3. **"弹出过量"可能只是下游行为**：下游若是"维持 N% 库存、其余丢弃"的容器，它对任何输入都返回全接受，本模组没有依据判断对方在丢东西。
4. **`ejectPerSlotLimit > 0` 会绕开 Mekanism 运输机**（颜色 / 物流逻辑），该模式因此默认关闭。
5. **硬依赖 Mekanism 内部实现**，只承诺 10.7.x；换版本需要重新核对注入点，启动自检会先报错。
6. **枚举常量是运行时追加的**，若其它模组也追加 `Upgrade` 需注意执行顺序（本项目插在 TAIL）。
7. **无客户端配置项**，节奏与全量策略只通过上面的服务端配置调整。

## 兼容性

| 类型 | 目标 | 版本 |
|---|---|---|
| 硬依赖 | `mekanism` | `[10.7.19,10.8)` |
| 硬依赖 | `neoforge` / `minecraft` | `[21.1,)` / `1.21.1` |
| 软依赖 | 无 | JEI / Jade / spark / Observable 只在开发期使用，运行期不引用 |

已验证：Mekanism 10.7.19.85 + NeoForge 21.1.264 / 21.1.265，单独与多模组环境均可启动并工作。

## 构建与安装

```bash
./gradlew build     # 产物 build/libs/mek_thermal_io-1.21.1-<ver>.jar
```

JDK 21 + Gradle wrapper 9.2.1 + moddev 2.0.107；依赖 `mavenCentral()` 与 Mekanism 官方 maven（`https://modmaven.dev/`）。

安装：把 jar 放进 `mods/`，同时需要 Mekanism 10.7.x。

## 许可

[LGPL-3.0](LICENSE)。可自由使用、修改、随整合包分发；分发修改版时请同样以 LGPL-3.0 开源你的改动。
