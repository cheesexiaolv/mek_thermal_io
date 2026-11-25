# Mek Thermal IO

把 **Mekanism 机器的抽入 / 弹出**换成 **Thermal 系列（Thermal Expansion）的手感**的 NeoForge 模组。

| 项 | 值 |
|---|---|
| modid | `mek_thermal_io` |
| 显示名 | Mek Thermal IO |
| Minecraft | 1.21.1 |
| 平台 | NeoForge 21.1.x（实机 AQS 0.2.6 = 21.1.264；本项目钉 21.1.265） |
| 编译依赖 | Mekanism 10.7.19.85（= 实机 jar 版本，硬依赖） |
| JDK / Gradle | 21 / wrapper 9.2.1（moddev 2.0.107） |
| 包名 | `com.cheesexiaolv.mekthermalio` |

## 功能

1. **弹出（覆盖 Mekanism 原版）**
   - 输出面由 Mekanism 现有的 side config（I/O 配置页）决定，自动弹出开关仍是 Mekanism 那个开关；
   - 物品：不再按 Mekanism 的 10 tick 节奏，改为每 tick 尽可能把输出槽清空；
   - 流体 / 化学品：不再受 Mekanism config 的 `fluidAutoEjectRate` / `chemicalAutoEjectRate` 限速，能弹多少弹多少；
   - **能量弹出保持原版，不做任何改动**。
2. **抽入（新增「抽入升级」）**
   - 升级物品塞进 Mekanism 机器自带的**升级槽**即生效，取出即关，不消耗；
   - 每个输入面每 tick 从相邻容器尽可能拉料，直到输入槽灌满；
   - 无自有 GUI，完全复用 Mekanism 现有界面。

## 构建

```bash
# 本机（D:\MC_mod\projects\mek_thermal_io-1.21.1）
./gradlew build            # 产物 build/libs/mek_thermal_io-1.21.1-<ver>.jar
```

- JDK 21 路径写在 `gradle.properties` 的 `org.gradle.java.installations.paths`（本机 foojay 联网不可靠，勿依赖自动下载）。
- 依赖来自 `mavenCentral()` + `https://modmaven.dev/`（Mekanism 官方 maven）。
- 若 Gradle 因 `maven.neoforged.net` 不可达而失败，加 `--offline`（本机缓存已有 21.1.265）。

## 安装 / 测试

- 开发环境：`./gradlew runClient`（Mekanism 以 `runtimeOnly` 进入 dev 运行）。
- 实机：`D:\PCL\tech\versions\AQS 0.2.6`（Mekanism 10.7.19.85 + 247 个模组）。

## 文档

- [`docs/design.md`](docs/design.md)：已核对的 Mekanism 10.7.19.85 内部结构（类/方法/行号）+ 实现方案 + 风险。
- [`docs/verify.md`](docs/verify.md)：逐轮验证记录（当前 Round 0：骨架/管线/同载启动全绿）。
- [`PLAN.md`](PLAN.md)：给 codex 的交接清单（任务、文件、验收）。
- [`AGENTS.md`](AGENTS.md)：本项目硬规则（构建、Mixin 约束、参考资料位置）。

仓库：<https://github.com/cheesexiaolv/mek_thermal_io>（private）

本模组不依赖 Thermal Series —— **Thermal 没有 1.21.1 版本**（Modrinth 最高 1.20.1，仅 Forge），"Thermal 式"指行为参考，源码见工作区 `reference/Thermal-1.19.2`。
