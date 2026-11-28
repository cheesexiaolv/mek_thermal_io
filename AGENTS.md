# AGENTS.md — mek_thermal_io（本项目硬规则）

> 工作区总规则见 `D:\MC_mod\AGENTS.md`；本文件只放**本项目**的硬约束。
> 规格：`docs/design.md`（唯一事实来源）；任务：`PLAN.md`。

## 1. 身份

| 项 | 值 | 说明 |
|---|---|---|
| modid | `mek_thermal_io` | 只允许 `[a-z0-9_]`；三处一致（`gradle.properties` / `@Mod` / `neoforge.mods.toml`） |
| 包名 | `com.cheesexiaolv.mekthermalio` | mixin 包 `...mekthermalio.mixin` |
| MC / loader | 1.21.1 / NeoForge 21.1.x | 工程钉 `neo_version=21.1.265`；实机 AQS 0.2.6 = 21.1.264 |
| Mekanism | 10.7.19.85 硬依赖 | `compileOnly` + `runtimeOnly` 同版本；运行期声明 `[10.7.19,10.8)`；升级 Mekanism 版本前先在实机确认并改 `mekanism_version_range` |

## 2. 构建

- 一律经 `gradlew`（Windows `gradlew.bat`）；lead 侧走 `mc_gradle`。
- JDK 21：`C:/Program Files/Microsoft/jdk-21.0.9.10-hotspot`（已写进 `org.gradle.java.installations.paths`）。本机 foojay 联网不可靠，别依赖自动下载。
- 依赖源：`mavenCentral()` + `https://modmaven.dev/`（Mekanism）。`maven.neoforged.net` 本机常不可达，必要时 `--offline`（21.1.265 已在缓存）。
- 产物命名：`mek_thermal_io-1.21.1-<ver>.jar`（`archivesName` 已配置）。
- dev 运行环境（`runtimeOnly`，不打包）：JEI 19.57.0.450 / Jade 15.10.6 / mekmm 1.4.2 走 maven；`mekanism_extras` 1.4.2、IMBlocker 5.6.2.1(neoforge)、MekanismGenerators 10.7.19、spark 1.10.124、Observable 5.4.4、Architectury 13.0.11、KotlinForForge 5.12.0 走 `libs/*.jar`（清单与 sha256 见 `libs/README.txt`；`libs/*.jar` 不入库，新克隆按 README 下载）。注：Observable 是 Kotlin 写的，缺 KotlinForForge 会 `NoClassDefFoundError: kotlin/enums/EnumEntriesKt`。
- 不要改 `build.gradle` / `gradle.properties` / `neoforge.mods.toml` 的版本与依赖，除非同步更新本节与 `docs/design.md`。

## 3. Mixin 规则

1. 目标是 Mekanism 类（`mekanism.*`）⇒ **`remap = false`**，不用 refmap（1.20.5+ 官方映射运行期，不需要 refmap）。
2. 注入一律 `require = 1`；`mek_thermal_io.mixins.json` 的 `defaultRequire` 已是 1，别调成 0。
3. **禁止 `@Redirect`**（冲突面最大）。优先 `@Inject`，其次 `@ModifyArg` / `@ModifyVariable`。
4. `@Unique` 成员前缀 `mek_thermal_io$`。
5. 静态目标方法（`TileEntityMekanism.tickServer`）的 handler 必须 `static`。
6. 取消原方法（cancellable）时要自己维护原方法负责的副作用——已知一项：`TileComponentEjector.outputItems` 末尾的 `tickDelay = 10`。
7. **新增 mixin 目标类必须同步登记到 `MixinSelfCheck.MIXIN_TARGETS`**：启动期强制加载目标类，注入点失配当场抛出，不等运行期。
8. `@WrapOperation` 可用（dev 运行内置 MixinExtras 0.5.5），但 `@Redirect` 一律禁用。

## 4. 不要做的事

- 不要试图新增 `mekanism.api.Upgrade` 枚举常量（封闭 enum，见 `docs/design.md §3.4`）。
- 不要让「抽入升级」实现 `IUpgradeItem`（会被 Mekanism 当普通升级消费掉）。
- 不要改能量弹出（用户明确要求不动）。
- 不要引入 Thermal 依赖（Thermal 没有 1.21.1）。
- 不要为某个 Mekanism 附属写专用兼容分支；兼容靠通用注入点 + 实机复验。

## 5. 参考资料（已就位）

- Mekanism 10.7.19.85 官方源码：`D:\MC_mod\reference\Mekanism-1.21.1-10.7.19.85\src\`
- Thermal 11.0（1.19.2，行为参考）：`D:\MC_mod\reference\Thermal-1.19.2\`
- 实机 jar：`D:\PCL\tech\versions\AQS 0.2.6\mods\Mekanism-1.21.1-10.7.19.85.jar`
- 反编译临时副本（可直接删）：`D:\MC_mod\.tmp\mek107\`

## 6. 交付

- 每轮改完：`gradlew build` 通过 + `docs/verify.md` 记录实测项。
- jar 归档到 `D:\MC_mod\jar\mek_thermal_io\`，旧版进 `D:\MC_mod\jar\_superseded\`。
- GitHub 仓库由 lead 维护；只在用户明确要求时上传/发布。
