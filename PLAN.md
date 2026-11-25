# PLAN — codex 交接清单

> 规格与 Mekanism 内部核对结论**只以** [`docs/design.md`](docs/design.md) 为准（含类/方法/行号）。
> 本文件只排任务、定边界、定验收。
>
> 分工：**codex 写代码（`src/main/java` + `src/main/resources` 下的 assets/data/lang）**；
> 工作区构建、依赖/版本、文档、GitHub、实机验收由 lead 负责。**构建脚本与 mods.toml 不要改**，需要改先提。

## 0. 现状（已由 lead 完成）

- 工程：`D:\MC_mod\projects\mek_thermal_io-1.21.1`，`mc_scaffold` 生成后已改好：
  - `gradle.properties`：`mod_id=mek_thermal_io`、`neo_version=21.1.265`、`mekanism_version=1.21.1-10.7.19.85`、JDK21 路径已钉。
  - `build.gradle`：moddev 2.0.107 + `compileOnly`/`runtimeOnly` Mekanism 主 jar + modmaven 仓库；`archivesName=mek_thermal_io-1.21.1`。
  - `neoforge.mods.toml`：1.21.1 形态（`modLoader`/`loaderVersion`/`license`）+ neoforge/minecraft/**mekanism** 硬依赖 + `[[mixins]]`。
  - `mek_thermal_io.mixins.json`：`package=com.cheesexiaolv.mekthermalio.mixin`，`defaultRequire=1`。
  - `MekThermalIo.java`（`@Mod` 入口）、`mixin/TileComponentEjectorMixin.java`（占位注入，证明命中 `tickServer`）。
  - `MixinSelfCheck.java`：`FMLCommonSetupEvent` 阶段强制加载三个 mixin 目标类（`Class.forName(..., false, ...)`，不初始化），**注入点失配 → 启动即抛**。新增 mixin 目标必须同步加进它的 `MIXIN_TARGETS`。
- **已验证**：`gradlew build` 通过，产物 `build/libs/mek_thermal_io-1.21.1-0.1.0.jar`，mixin 配置与 Mekanism 依赖均已进 jar；`runServer` 实跑通过（Mekanism 10.7.19 + 本模组同载，Mixin 0.8.7 / **MixinExtras 0.5.5**，三个目标类加载无 `MixinApplyError`），记录见 `docs/verify.md`。

## 1. 任务（按顺序，每步可单独构建通过）

### T1 物品与注册骨架
- 新增 `com.cheesexiaolv.mekthermalio.registry.ModItems`：`DeferredRegister.Items`，id `insert_upgrade`，`stacksTo(1)`，挂 mod bus。
- 新增 `com.cheesexiaolv.mekthermalio.item.ItemInsertUpgrade`（`Item` 子类即可，**不要实现 `mekanism.common.item.interfaces.IUpgradeItem`** —— 会让 Mekanism 把它当普通升级消费）。
- 资源：`assets/mek_thermal_io/models/item/insert_upgrade.json`、`textures/item/insert_upgrade.png`（16×16，先给单色/占位，美术后补）、`lang/en_us.json` + `lang/zh_cn.json`（`item.mek_thermal_io.insert_upgrade`）。
- 完成判据：`build` 过；`runClient` 里 `/give @s mek_thermal_io:insert_upgrade` 能拿到、有图标与名字。

### T2 升级槽放行（design §4.1 M5/M6）
- 新增 `mixin/UpgradeInventorySlotMixin`：`@Mixin(value = UpgradeInventorySlot.class, remap = false)`
  - `@ModifyArg` 命中 `input` 方法里 `new UpgradeInventorySlot(listener, predicate)` 的 **index 1**，把 `canInsert` 换成 `(stack, type) -> 原判定 || stack.is(ModItems.INSERT_UPGRADE.get())`。
  - `@ModifyArg` 命中私有构造里 `super(...)` 的 **index 2**（validator），同样 OR 上我们的物品。
- 两个注入都 `require = 1`，失败要在启动期炸出来。
- 完成判据：`runClient` 里能把升级物品**放进机器的升级槽**（GUI 里点不进去或被弹出即为失败），且槽里不会被 Mekanism 吞掉（放 5 秒后仍在）。

### T3 抽入逻辑（design §4.2 M7）
- 新增 `mixin/TileEntityMekanismMixin`：`@Mixin(value = TileEntityMekanism.class, remap = false)`，`@Inject(method = "tickServer", at = @At("HEAD"), require = 1)`，**handler 必须是 `static`**（目标方法是 `public static void tickServer(Level, BlockPos, BlockState, TileEntityMekanism)`，签名见 design §3.1）。
- 新增 `logic/AutoInsertHandler`（纯逻辑，便于单测/复用）：判定升级槽 → 取输入面 → 从邻接 `IItemHandler` 抽到 `DataType.INPUT` 的 `InventorySlotInfo` 槽，**每 tick 尽可能灌满**。
- 缓存：`BlockCapabilityCache` 按面缓存，放 `@Unique` 字段或 `WeakHashMap`；不要每 tick 直接 `getCapability` 全量扫描。
- 完成判据：见 design §6 的抽入两项。

### T4 弹出：物品（design §4.1 M1）
- 在 `TileComponentEjectorMixin` 里把占位换成 `@Inject(method = "outputItems", at = @At("HEAD"), cancellable = true, require = 1)`，取消原版并实现：
  - 遍历 `info.getSupportedDataTypes()` 里 `canOutput()` 且 `InventorySlotInfo` 非空的类型；
  - 输出面 = `getSidesForData(...)` 同语义（可 `@Shadow` 复用原方法，**优先复用**，别抄一份）；
  - 每 tick 尽量把输出槽物品推到各面容器，**面间轮转**（记录上次起始面，`@Unique` int）；
  - `@Shadow private int tickDelay;` 并保持为 0（design §5.1 的风险）。
- 完成判据：富集仓/粉碎机接箱子，输出槽每 tick 清空；关闭 GUI 自动弹出开关后停止。

### T5 弹出：流体 + 化学品（design §4.2 M2/M3）
- 同 mixin 内 `@ModifyArg(method = "eject", at = @At(value = "INVOKE", target = "Lmekanism/common/util/ChemicalUtil;emit(...)"), index = 2)` → 返回罐内实际存量。
- 同法处理 `FluidUtils.emit(...)` 的 rate。
- **不要碰 `CableUtils.emit(...)`（能量）**。
- 完成判据：电解分离机/化工厂的输出罐不再受 config 限速，抽干速度跟随下游接收能力。

### T6 配方与创造标签
- `data/mek_thermal_io/recipe/insert_upgrade.json`（`minecraft:crafting_shaped`，材料先给一版：铁锭 + 漏斗 + 红石）。
- 创造标签挂到 Mekanism 的物品栏（`mekanism` 那页）或在自身 `data/...` 里注册；实现方式以 Mekanism 10.7 的 `MekanismCreativeTabs` 为准（查 sources）。
- 完成判据：JEI 能查到配方，创造栏能找到物品。

### T7 自查
- `gradlew build` 通过；`runClient` 走一遍 design §6 全部条目；把 `design.md §6` 的勾选结果写到 `docs/verify.md`（新建，含日志/截图路径）。
- 已知不确定项（design §5 第 7 条：方块拆成物品丢升级）要专门验一次。

## 2. 硬约束

1. 只改 `src/main/java/**`、`src/main/resources/assets|data|lang`、`mek_thermal_io.mixins.json`。`build.gradle` / `gradle.properties` / `neoforge.mods.toml` 由 lead 维护。
2. 所有 mixin 目标都是 Mekanism 类：**必须 `remap = false`**；注入一律 `require = 1`（`defaultRequire` 已是 1）。
3. mixin 内的 `@Unique` 成员统一 `mek_thermal_io$` 前缀，避免与 Mekanism 及附属撞名。
4. 不要新增第三方依赖；不要引 Thermal（1.21.1 不存在）。
5. 资源 id 全部 `mek_thermal_io:` 命名空间；lang key 以 `mek_thermal_io.` 开头。
6. 不许 `@Redirect`（冲突面最大）：优先 `@Inject`，其次 `@WrapOperation` / `@ModifyArg`。**`@WrapOperation` 可用**——dev 运行已确认内置 MixinExtras 0.5.5，注入点用 `com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation`，不要额外加依赖。
7. 新增 mixin 目标类时，同步把类名加进 `MixinSelfCheck.MIXIN_TARGETS`（否则失配只在运行期静默暴露）。
7. 改完必须让 `gradlew build` 通过再交接；构建不过不算完成。

## 3. 交接

- codex 完成后交回：变更文件清单 + 每条 T1~T7 的完成情况 + 未解决项。
- lead 负责：`mc_gradle build` 复验 → 实机 AQS 0.2.6 部署验收 → 更新 `docs/design.md` / `docs/verify.md` → 打 tag 发 GitHub Release。
