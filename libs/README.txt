libs/ —— 开发期运行环境用的第三方 jar
=====================================

这里的 jar 只用于 dev run（runClient / runServer），不会打进交付 jar。
**不要提交到仓库**（.gitignore 已排除 *.jar）；克隆后需按下面来源自行下载同名文件。

| 文件 | 来源 | SHA-256 |
|---|---|---|
| mekanism_extras-1.21.1-1.4.2.jar | MekanismExtras（Lost Myself）· GitHub releases / CurseForge · https://github.com/lostmyself8/Mekanism-Extras | E2DEDB74E2D498774C0D2E7FEE8DE2A064877D326E81D007686739DBA0D3DA25 |
| MekanismGenerators-1.21.1-10.7.19.85.jar | Mekanism 官方 modmaven 的 `generators` 分类件（modmaven.dev/mekanism/Mekanism/…） | 0E5783B111E756F27B48C62B2F0E02FFF750C77F7985FF809BFADC5F444BA4AC |
| IMBlocker-5.6.2.1-neoforge+1.20.6-1.21.8.jar | Modrinth `imblocker-original` 5.6.2.1 的 **neoforge** 文件（同版本还有 fabric 文件，maven 会拿错，所以本地放） | E41DC09209A527B839E79080B9103E138AAFC850AE81C8274C306E639E9C623A |
| spark-1.10.124-neoforge.jar | Modrinth `spark` 1.10.124-neoforge（实机同版本；本机代理常关，maven 不稳定故本地放） | 647E8A81AFBE414DBA1DF4BA15FD06C5D32D4CB544E68828405E8E074C2E16DB |
| observable-5.4.4.jar | Observable（tasgon）5.4.4，实机同版本 | F344B47B58F4FD48D1AA95EE4D5C16252B5E5BD39F829FABC96B27097202D2E5 |
| architectury-13.0.11-neoforge.jar | Architectury API 13.0.11（Observable 的硬依赖 `[8,)`） | 9CC92F2C09533FC5482C60F993BD891C655A0E32B637037CDCB7C2B23ADEDEEB |
| kotlinforforge-5.12.0-all.jar | Kotlin For Forge 5.12.0（Observable 是 Kotlin 写的，缺它报 `NoClassDefFoundError: kotlin/enums/EnumEntriesKt`） | 095AED94F21B4E55895B21EA957750AE3AB829FBCFC6D3C66A3489F5F1128D46 |

以下 mod 走 maven 自动下载，不必放这里（版本见 gradle.properties）：

| mod | 坐标 | 实机 jar SHA-256 |
|---|---|---|
| JEI 19.57.0.450 | `mezz.jei:jei-1.21.1-neoforge:19.57.0.450`（BlameJared maven） | 238B20C943BB7C1E4ED387B2D1BC463C656F44AB7C388DA1EEE148F54D383B52 |
| Jade 15.10.6 | `maven.modrinth:jade:15.10.6+neoforge` | 276F1F65A20D04F536989C4F311949D770B52C440C23C2B904A08860F3C93810 |
| IMBlocker 5.6.2.1 | `maven.modrinth:imblocker-original:5.6.2.1` | E41DC09209A527B839E79080B9103E138AAFC850AE81C8274C306E639E9C623A |
| Mekanism: MoreMachine 1.4.2 (`mekmm`) | `maven.modrinth:mekanismmoremachine:1.21.1-1.4.2` | F019B2D47D4DD6DFD72F066BB86B1572AA9089AC530221EF2B2FF136218F3C53 |

版本全部对齐实机实例 `D:\PCL\tech\versions\AQS 0.2.6\mods\`（2026-11-28 抄录）。
核对方法：`Get-FileHash <jar> -Algorithm SHA256`，与上表不一致说明拿到的是别的版本。
