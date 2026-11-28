# Mek Thermal IO — 设计规格（已定稿 2026-11-25）

> 结论来源分两类，全文标注：
> - **直读** = 直接读 Mekanism 10.7.19.85 官方 sources jar（`reference/Mekanism-1.21.1-10.7.19.85/src/`，行号以此为准）；
> - **推断** = 由调用链/行为反推，实现前需再核。

## 1. 决策（用户已拍板，不再讨论）

| 项 | 决定 |
|---|---|
| modid / jar | `mek_thermal_io` / `mek_thermal_io-1.21.1-<ver>.jar` |
| MC / 平台 | 1.21.1 / NeoForge 21.1.x（实机 AQS 0.2.6 = 21.1.264，工程钉 21.1.265） |
| Mekanism | 10.7.19.85，**硬依赖**（`compileOnly` + `runtimeOnly`，非 api jar） |
| Thermal 依赖 | **无**。Thermal 没有 1.21.1（Modrinth 最高 1.20.1、仅 Forge）⇒ "Thermal 式"= 行为参考 |
| 弹出覆盖范围 | 物品 + 流体 + 化学品（gas/infuse/pigment…）；**能量保持原版不动** |
| 弹出速率 | "能弹多少弹多少"：不受 Mekanism config 的 `fluidAutoEjectRate` / `chemicalAutoEjectRate` 限速 |
| 抽入 | 新增「抽入升级」物品，**塞进 Mekanism 机器自带的升级槽**即生效，取出即关，**不消耗** |
| 抽入速率 | 每个输入面每 tick 尽可能灌满输入槽 |
| GUI | 无自有 GUI，完全复用 Mekanism 现有界面 |

## 2. 参考资料（已就位，不要重新下载）

| 内容 | 路径 |
|---|---|
| Mekanism 10.7.19.85 官方源码 | `D:\MC_mod\reference\Mekanism-1.21.1-10.7.19.85\src\` |
| 同版本 sources jar / 主 jar | `D:\MC_mod\reference\Mekanism-1.21.1-10.7.19.85\Mekanism-1.21.1-10.7.19.85-sources.jar` |
| Thermal 11.0（1.19.2）源码，行为参考 | `D:\MC_mod\reference\Thermal-1.19.2\`（`thermal_expansion_src` / `thermal_core_src` / `cofh_core_src`） |
| 实机 Mekanism jar（对照 sha256 用） | `D:\PCL\tech\versions\AQS 0.2.6\mods\Mekanism-1.21.1-10.7.19.85.jar` |

## 3. Mekanism 内部结构（直读核对表）

### 3.1 机器 tick 入口
- `TileEntityMekanism.tickServer(Level, BlockPos, BlockState, TileEntityMekanism)` — `mekanism/common/tile/base/TileEntityMekanism.java:629`，**静态方法**，所有 Mekanism 机器方块实体的 Ticker 都指向它（推断：`MekanismTileEntityBlock` 统一挂 ticker）。
- 该方法内 line 642 调 `tile.upgradeComponent.tickServer()`（升级槽消费逻辑）。
- 自动弹出**不在这里**：由各机器自己的 `onUpdateServer()` 里调 `ejector.tickServer()`（推断，需在实现时任一机器上确认）。

### 3.2 自动弹出：`TileComponentEjector`
文件：`mekanism/common/tile/component/TileComponentEjector.java`

- `tickServer()` line 141-160：
  - 遍历 `EnumUtils.TRANSMISSION_TYPES`，只处理 `configInfo.get(type) != null && isEjecting(info, type)`；
  - `ITEM` 分支受 `tickDelay` 限制（line 150-154）：`tickDelay == 0` 才 `outputItems(facing, info)`，否则自减；
  - 其它类型（除 `HEAT`）每 tick 直接 `eject(type, facing, info)`。
- `isEjecting(info, type)` line 137-138：`info.isEjecting() && (canEject == null || canEject.test(type))` —— **这就是 GUI 里那个"自动弹出"开关**，必须保留。
- `eject(...)` line 175-245：按 `DataType.canOutput()` 收集输出面 → 逐个容器：
  - 化学品 `ChemicalUtil.emit(caches, tank, chemicalEjectRate.getAsLong())` — line 227
  - 流体 `FluidUtils.emit(caches, (IExtendedFluidTank) entry.getKey(), fluidEjectRate.getAsInt())` — line 231
  - 能量 `CableUtils.emit(caches, container, energyEjectRate == null ? container.getMaxEnergy() : energyEjectRate.getAsLong())` — line 244（**不动**）
- `outputItems(Direction facing, ConfigInfo info)` line 269：只处理 `InventorySlotInfo`；`InventoryUtils.getEjectItemMap(new EjectTransitRequest(handler), inventorySlotInfo.getSlots())` 聚合输出槽物品，逐个面 `ejectMap.eject(tile, capability, 0, outputColorFunction)`；方法末尾 `tickDelay = 10`（直读，约 line 318）。
- 速率字段来源：构造注入 `chemicalEjectRate` / `fluidEjectRate` / `energyEjectRate`，默认取 `MekanismConfig.general.chemicalAutoEjectRate` / `fluidAutoEjectRate`（推断其在 `MekanismConfig.general`，实现时以构造器默认值为准）。
- `getSidesForData(info, facing, dataType)` line 332：把 `RelativeSide` + `DataType` 翻成实际 `Direction` 集合。
- `hasStrictInput()` line 354：**只被 Logistical Transporter 使用**（`TransporterUtils:91`、`InventoryNetwork:71`），与机器自身弹出/抽入无关。

### 3.3 升级槽：`TileComponentUpgrade` + `UpgradeInventorySlot`
- `TileComponentUpgrade`（key `component_upgrade`）：
  - `tickServer()` line 72 起：只在 `canCheckUpgrades` 为真时检查一次；只有 `stack.getItem() instanceof IUpgradeItem` 才会被消费（line 75）。
    ⇒ **我们的物品只要放行到槽里，就不会被吞**。
  - `applyImplicitComponents` line 196：方块物品形态用 `upgradeSlot.setStack(...)`（**走校验**，见 3.4）。
  - `deserialize/serialize`：`ContainerType.ITEM.saveTo/readFrom` → `readFrom` 走 `setStackUnchecked`（`BasicInventorySlot`），所以我们的物品**能正常存档/读档**。
- `UpgradeInventorySlot`（`mekanism/common/inventory/slot/UpgradeInventorySlot.java`）：
  - `input(listener, supportedTypes)` line 24-34：`canInsert = (stack, type) -> item instanceof IUpgradeItem && supportedTypes.contains(type)`；
  - 私有构造 line 40-43：`super(manualOnly(), canInsert, stack -> stack.getItem() instanceof IUpgradeItem, listener, 0, 0)`，第三个参数是 `validator`（`BasicInventorySlot.isItemValid` 用它，GUI 手动放入走这条）。
  - ⇒ 放行我们的物品**要改两处**：`canInsert` 与 `validator`。

### 3.4 `mekanism.api.Upgrade` 是封闭 enum
`mekanism/api/Upgrade.java`：`SPEED / ENERGY / FILTER / CHEMICAL / MUFFLING / ANCHOR / STONE_GENERATOR` 七个常量，`BY_ID`/`CODEC` 都按枚举固化。
⇒ **不可能**新增升级类型；抽入升级只能是本 mod 自己的物品 + 自己的判定逻辑（不要试图把它塞进 `upgrades` map）。

### 3.5 面配置
`TileComponentConfig` / `ConfigInfo` / `DataType`（`mekanism/common/tile/component/config/`）：`DataType.canOutput()` / `canInput()`；`ConfigInfo.getSlotInfo(DataType.INPUT)` → `InventorySlotInfo.getSlots()` = 机器输入槽。

## 4. 实现方案（与当前源码一致，2026-11-28 核对）

### 4.1 弹出 / 抽入的节奏：按运行周期，而非每 tick
核心：`logic/MachineIoCycle`（每台机器一个），按"加工完成一次"计数；加工中不动，周期结束时统一 IO。

| 组件 | 位置 | 作用 |
|---|---|---|
| 周期窗口 | `TileEntityMekanismMixin#mek_thermal_io$runAndTransfer`（`@WrapOperation` 包 `onUpdateServer()`） | 每 tick 开窗（`beginTick`）→ 跑原 tick → 收尾按 `transfersDue()` 次数执行 `eject()` + 抽入 |
| 完成计数 | `CachedRecipeMixin`（`recordProcessing` / `recordCompletion`）、`TileEntityFormulaicAssemblicatorMixin`、`TileEntityOredictionificatorMixin` | 记录本次 tick 是否在加工、完成了几次 |
| 节奏 | `MachineIoCycle#transfersDue()` | 加工中：本 tick 完成过加工就 **1 轮**（不再按完成次数放大，因为单轮本身是全量）；空闲：每 20 tick 1 轮 |
| 退出原节奏 | `TileComponentEjectorMixin#mek_thermal_io$deferUntilAfterProcessing`（`@WrapOperation` 包 `isEjecting`） | 物品/流体/化学品在窗口内被压制，交给周期末统一弹；能量不在 timed 类型里 ⇒ **保持原版每 tick 行为** |
| 实际弹出 | `TileComponentEjectorMixin#mek_thermal_io$ejectCycle()` → 原 `outputItems` / `eject` | 物品：HEAD 取消原版后自实现，面轮转、**多趟重建请求**直到推空（Mekanism 的 `BasicInventorySlot#extractItem` 单次返回被夹到 `getMaxStackSize()`，一趟最多 64/格，所以必须多趟）；流体/化学品：`@ModifyArg` 把 `emit` 的 rate 换成罐内实际量 |

- 周期跟随**实际配方耗时**：200t 的配方加速到 20t，就是 20t 弹一次。
- "至少弹出本次产出"由"周期完成即触发 + 一次推空"共同保证；未加工时也不会永久堵着（1 秒一次兜底）。

### 4.2 抽入升级：作为真实的 Mekanism 升级类型
- `UpgradeMixin`：`@Inject(method="<clinit>", at=TAIL, order=1100)` + `@Invoker("<init>")` 向 `mekanism.api.Upgrade` **追加常量** `MEK_THERMAL_IO_INSERTION`（max=1），随后重建 `$VALUES` / `CODEC` / `BY_ID` / `STREAM_CODEC`。
  - 追加在原生常量**之后** ⇒ 原生 7 个常量的 ordinal 不变，旧存档/旧数据不串位。
- `ItemInsertUpgrade extends mekanism.common.item.ItemUpgrade`（`getUpgradeType` = 我们的常量）⇒ 升级槽校验、消耗、GUI 行、卸载全走 Mekanism 原生路径，**不需要再改 `UpgradeInventorySlot`**。
- `UpgradeUtilsMixin#getItem`：卸载/掉落时把该常量映射回 `mek_thermal_io:insert_upgrade`。
- `TileEntityMekanismMixin#getSupportedUpgrade`：机器若在物品/流体/化学品三类里有输入容器，则把我们的常量加进 supported 集合（`AutoInsertHandler.withInsertionSupport` 动态包装，避免在升级组件构造期取不到 config）。
- `AutoInsertHandler`：`isUpgradeInstalled(INSERTION)` 判定；按 `DataType.INPUT*` / `INPUT_OUTPUT` 面，从相邻 `IItemHandler` / `IFluidHandler` / `IChemicalHandler` 拉满输入容器；能力缓存按面复用。

### 4.3 物品注册
- `DeferredRegister.Items`：`insert_upgrade`（`Item.Properties().stacksTo(1)`），lang + 模型 + 配方（`minecraft:crafting_shaped`）。
- 创造模式标签页挂到 Mekanism 的标签（`mekanism` 的 creative tab，或自建）。

### 4.4 原版升级上限：**不介入**（2026-11-28 决定）
- 曾有一版把 SPEED / ENERGY / CHEMICAL 的单机可装张数从 8 放宽到 16（`@WrapOperation` 拦 `TileComponentUpgrade#addUpgrades` 内的 `Upgrade#getMax()`），**已删除**：这属于整合包的平衡决策，本模组不应内置。
- 现在 `Upgrade#getMax()` 与安装闸门都保持 Mekanism 原样；`src` 里不再有 `TileComponentUpgradeMixin`。
- 前车之鉴（若将来真要做）：**不能直接改 `Upgrade#getMax()`** —— `MekanismUtils.fractionUpgrades`（`common/util/MekanismUtils.java:222-227`）按 `installed / getMax()` 归一化，`getTicksD:327` / `getEnergyPerTick:359` / `getMaxEnergy:392` 全用它；改 `getMax()` 会把每张升级效果砍半，16 张 == 原来 8 张。

### 4.5 配置（COMMON）

配置文件 `config/mek_thermal_io-common.toml`，由 `config/ModConfig`（`ModConfigSpec`）注册：

| 键 | 默认 | 落点 |
|---|---|---|
| `idleIntervalTicks` | 20（范围 1..72000） | `MachineIoCycle#transfersDue` 的待机分支 |
| `thermalEjectEnabled` | true | `TileComponentEjectorMixin` 的 4 个注入点（`isEjecting` 压制、`outputItems` 替换、`eject` 的化学/流体速率） |
| `ejectPerSlotLimit` | 0（不限，范围 0..1000000） | `TileComponentEjectorMixin#mek_thermal_io$ejectToSide`：`>0` 时走直连插入按格限流 |

- 读取统一走 `ModConfig` 的静态方法，**配置未加载时回退默认值**（mixin 可能早于配置加载，直接 `get()` 会抛 "Cannot get config value before config is loaded"）。
- `thermalEjectEnabled=false` 只影响 eject 侧，**抽入不受影响**：抽入由机器 tick 驱动（`TileEntityMekanismMixin` + `AutoInsertHandler`），只读 `idleIntervalTicks`。
- `ejectPerSlotLimit>0` 的直连路径不经过 `TransitRequest`，因此不再走 Mekanism 运输机的颜色/物流逻辑（`CursedTransporterItemHandler`）——这是该选项默认关闭的原因。

## 5. 风险 / 已知坑

1. **M1 取消整段方法后必须自己维护 `tickDelay`**，否则 `tickServer` 的 ITEM 分支会因 `tickDelay != 0` 卡住不调用我们（我们自己按周期弹，所以置 0 即可）。
2. **`@ModifyArg` 对 `emit` 的 rate 注入**要确认形参序号（`ChemicalUtil.emit(caches, tank, long)` → index 2）；`ChemicalUtil`/`FluidUtils` 是 Mekanism 内部类，`remap = false`。
3. **M5/M6 只放行我们的物品**，不要放开 `IUpgradeItem` 判定本身，否则其它模组的"伪升级"也会进槽。
4. **M7 挂在静态方法上**：handler 必须 `static`，且方法可能被 Mekanism 附属（Mekanism Extras 等）重定向/覆盖——`require = 1` 让失配在启动期炸出来。
5. **不碰能量**：不要顺手把 `CableUtils.emit` 的 rate 也改了。
6. **Thermal 参考语义**：TE 的自动输出是"每个输出面独立 + 每周期定量"，本模组按用户要求改成"能弹多少弹多少"，只有"面配置 + 总开关"沿用 Thermal 手感，不要照抄 TE 的限速。
7. **`applyImplicitComponents`**（3.3）走校验：方块被拆成物品时可能丢我们的升级物品；首次验收若发现，再做 M8。
8. **Mekanism 附属共存**：`mekanism_extras` / `mekanismsun` / `Applied-Mekanistics` 等若也 mixin `TileComponentEjector`，会出现注入顺序问题；实机 247 模组环境必须复验。

## 6. 验收清单

- [ ] `gradlew build` 通过（含 mixin 类编译）。
- [ ] dev `runClient`：任意加工机（如富集仓）接箱子，输出槽每 tick 被清空；关掉 GUI 的自动弹出 → 停止。
- [ ] 流体/化学品：电解分离机/化工厂，输出罐被立即抽走（不再受 config 限速）。
- [ ] 能量：能量立方/机器的能量输出行为与不装本模组时一致。
- [ ] 抽入：升级槽放入抽入升级 → 机器从输入面相邻箱子拉料，拉到输入槽满；取出升级 → 停止；重进世界后状态保持。
- [ ] 实机 AQS 0.2.6：能进世界、能开机器 GUI、无 `crash-reports`；与 Mekanism 附属共存无 `Mixin apply failed`。
