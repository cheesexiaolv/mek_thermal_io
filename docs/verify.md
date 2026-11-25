# 验证记录

> 每轮改完追加一节；结论必须能对上日志/产物路径。`--` 表示尚未验证。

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
