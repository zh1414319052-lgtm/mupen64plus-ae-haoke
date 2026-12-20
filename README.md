# 任天堂六十四模拟器前端 / Mupen64Plus AE (Haoke Optimized Edition)

> **浩科优化版（Haoke Optimized Edition）** — 基于开源项目 [mupen64plus-ae/mupen64plus-ae](https://github.com/mupen64plus-ae/mupen64plus-ae)（上游提交 `33bf702`，版本 `3.0.249 (beta)`，`GPL-3.0-or-later`）二次优化修改，**非上游官方发布**。原项目版权、名称及商标权利仍归 Paul Lamb 及全体上游贡献者所有。

- **统一公开下载入口 / Official Haoke Download Page**: [https://www.haoke.org/software/17206ee05ed71169](https://www.haoke.org/software/17206ee05ed71169)
- **当前正式版本 / Current Formal Release**: `3.0.249-haoke.3` (`versionCode = 252`, Android `minSdk = 28`, `targetSdk = 36`, ABIs: `arm64-v8a` / `armeabi-v7a` / `x86` / `x86_64`)
- **正式版包体校验 / Artifact Integrity**:
  - Package / Application ID: `org.mupen64plusae.v3.alpha`
  - APK Size: `34,286,312 bytes`
  - APK SHA-256: `790909402c8d3153011d34a52e627fe6ccb92ffafe0e827ede3191be1204a44f`
  - Signing Certificate SHA-256 (`CN=Haoke Tools - Mupen64Plus AE, O=Haoke Tools, C=CN`, RSA-4096): `696f85d9e37da776bec57185a15170bf6c8eb540b04d5a2d4d9138f9b7ff4f34`

## 本版实际改动 / What's Changed in 3.0.249-haoke.3

1. **全新「方案 B · 经典灰白掌机实感（Retro N64 Tactile Warm Light）」界面与配套自适应图标**
   - 重设全应用浅色温润卡带灰（`#F2F1EC`）与纯白高对比卡片（`#FFFFFF`）视觉体系、N64 四色点缀标识、圆角封面卡片、收藏角标、游玩时长胶囊、空库引导卡片、侧边抽屉品牌头、预设向导与可视化存档弹窗，以及浅色系统状态栏/导航栏适配；同时保持游戏运行画面与触控编辑器为深色高对比画布，避免游戏画面发灰。
   - 新增配套自适应应用图标（`ic_launcher_background` / `ic_launcher_foreground` / Android 13+ `ic_launcher_monochrome` 与全密度旧版位图，主体居中位于安全圆内）。
2. **中英双语体验与系统首选语言严格跟随**
   - 完整对齐简体中文与英文字符串及内置配置译名，主进程与 `:EmulationProcess` 统一按系统语言列表首位自动切换中文（`任天堂六十四模拟器前端`）或英文（`Mupen64Plus AE`）。
3. **10 项核心功能增强**
   - 内置经典 N64 游戏中文名库与中英双语检索、收藏/最近游玩筛选胶囊与跨进程游玩时长统计；
   - 可视化 0–9 即时存档缩略图/备注与自动存档历史管理；
   - 横竖屏独立触控布局、触控编辑器 5% 网格吸附/对称辅助线/30 步撤销/重置、连发（Turbo）与一键组合键宏（Combo）；
   - 外接蓝牙/USB 手柄自动隐藏虚拟触控按键；
   - 新手空库引导卡与 6 档单游戏画质/性能一键预设向导；
   - 一键完整 ZIP 备份/恢复（自动剔除敏感凭据并校验 Zip-Slip 路径安全）；
   - 游戏内可折叠快捷浮标（快进/快存/快读/存档槽）与 4:3 复古装饰边框。
4. **浩科 Ed25519 签名更新通知与开源合规声明**
   - 集成纯 Java RFC 8032 Ed25519 签名校验的浩科 Android v1 更新客户端（仅请求 `https://www.haoke.org`，固定公钥 `haoke-updates-000ef7a45a5a58d5`，无广告、无账号、无遥测、不自动下载安装）；
   - 在抽屉「关于」新增「检查浩科版更新」与「开源许可与源码声明」入口。

## 验证记录 / Verification

- **单元测试（JVM Unit Tests）**: `:app:testDebugUnitTest` — **9/9 通过**（含 `HaokeUpdateValidatorTest` RFC 8032 Ed25519 与线上签名包互操作验证、跨产品/证书/通道隔离校验、`LocaleContextWrapperTest`）。
- **包体与签名验真**: `apksigner verify`（v2 签名通过，RSA-4096 证书 SHA-256 一致）、`aapt2 dump badging`（中英文标签、版本与自适应图标核验通过）、无敏感信息泄漏。
- **物理真机实测（Redmi K30 Pro / Android 12, 1080×2400 @ 440dpi, 60Hz）**: 正式签名版安装、冷启动 `375ms`、全页面与弹窗视觉交互、系统自适应图标遮罩与 Release 流畅度（`dumpsys gfxinfo`: `Janky frames 2.47%`、`P95 15ms`、零崩溃/零 ANR）全部通过，并修复实测发现的浅色设置页硬编码黑底、配置列表/顶栏白色图标不可见、扫描药丸按钮点击绑定与弹窗标题字重 4 项问题。

---

# Upstream Project: Mupen64Plus-AE

Mupen64Plus, Android Edition (AE) is an Android user interface for Mupen64Plus.

- Upstream Repository: [https://github.com/mupen64plus-ae/mupen64plus-ae](https://github.com/mupen64plus-ae/mupen64plus-ae)
- Upstream Forum: [http://www.paulscode.com/forum/index.php](http://www.paulscode.com/forum/index.php)
- License: [GNU General Public License v3.0 or later](gpl-license)

## Build Instructions

1. Install JDK 21, Android SDK (`compileSdk 36`, `targetSdk 36`, `minSdk 28`), NDK `26.1.10909125`, and `awk` (`LC_ALL=C awk` supported on macOS/Linux).
2. Configure `local.properties` with `sdk.dir=<path-to-android-sdk>`.
3. Run unit tests: `./gradlew :app:testDebugUnitTest`
4. Build Release APK: `./gradlew :app:assembleRelease` (set `HAOKE_RELEASE_KEYSTORE`, `HAOKE_RELEASE_STORE_PASS`, `HAOKE_RELEASE_KEY_ALIAS`, `HAOKE_RELEASE_KEY_PASS` via process environment to sign with your own release keystore).
