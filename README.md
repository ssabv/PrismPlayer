<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="PrismPlayer" width="108" />

# 棱镜 · PrismPlayer

**原生 Android 液态玻璃视频播放器 · Emby / Jellyfin · Media3 + libmpv 双内核**

[![License: GPL-3.0-or-later](https://img.shields.io/badge/License-GPL--3.0--or--later-3b82f6.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20%7C%20API%2026%2B-3ddc84.svg?logo=android&logoColor=white)](app/build.gradle.kts)
[![ABI](https://img.shields.io/badge/ABI-arm64--v8a-7c5cff.svg)](app/build.gradle.kts)
[![Kotlin · Compose](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-a855f7.svg?logo=kotlin&logoColor=white)](app/build.gradle.kts)
[![Android checks](https://github.com/wenjiu20/PrismPlayer/actions/workflows/android.yml/badge.svg)](https://github.com/wenjiu20/PrismPlayer/actions/workflows/android.yml)
[![Release](https://img.shields.io/github/v/release/wenjiu20/PrismPlayer?include_prereleases&color=38d9f5)](https://github.com/wenjiu20/PrismPlayer/releases)

[界面预览](#-界面预览) · [核心特性](#-核心特性) · [双内核对比](#-media3--libmpv-双内核) · [架构概览](#-架构概览) · [下载安装](#-下载与安装) · [源码构建](#-源码构建) · [开源致谢](#-开源致谢)

</div>

---

**PrismPlayer（棱镜）** 是一款使用 **Kotlin + Jetpack Compose** 打造的原生 Android 视频播放器，专注于 **Emby / Jellyfin 多服务器媒体库管理**、**Liquid Glass 液态玻璃美学** 与 **Media3 + libmpv 双内核画质体验**。除了流畅的播放与硬解能力，还完整打通了弹幕、字幕、蓝光 ISO 直放、追剧日历、观影统计、离线缓存与本地视频打开等日常观影场景。

> 应用本身**不附带任何媒体资源、账号信息或在线服务密钥**。

---

## 📱 界面预览

<p align="center">
  <img src="docs/screenshots/02-player-engine.jpg" alt="Media3 + libmpv 双内核播放与切核面板" width="100%" />
  <br />
  <sub><b>Media3 + libmpv 双内核播放</b> · 顶部规格胶囊 · 实时解码信息 · 液态玻璃一键切核面板</sub>
</p>

<table align="center">
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/01-home.jpg" alt="首页高清轮播与液态玻璃底栏" width="260" /><br />
      <sub><b>首页轮播与动态氛围</b><br />高清大图 · 多源聚合评分 · 液态玻璃底栏</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/03-servers.jpg" alt="多服务器媒体库管理" width="260" /><br />
      <sub><b>多服务器管理</b><br />Emby / Jellyfin 切换 · 线路延迟 · 数量统计</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/04-continue-watching.jpg" alt="跨服继续观看" width="260" /><br />
      <sub><b>继续观看</b><br />按服务器分组 · 进度与剩余时长一目了然</sub>
    </td>
  </tr>
</table>

<table align="center">
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/05-calendar.jpg" alt="追剧日历与更新排期" width="260" /><br />
      <sub><b>追剧日历</b><br />月/周视图切换 · 订阅筛选 · 开播提醒</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/06-stats.jpg" alt="观影统计与时段分布" width="260" /><br />
      <sub><b>观影统计</b><br />累计时长 · 连续天数 · 偏好与时段分布</sub>
    </td>
  </tr>
</table>

> <sub>说明：以上截图来自作者个人测试环境。公开仓库与 GitHub Actions 构建包默认使用 100% 原创矢量评分图标与原创矢量「极简纯色」及「棱镜默认 / 极简磨砂」内置徽章（不含第三方品牌商标图），如需图片徽章可在「设置 → 徽章」中自行导入 `.zip` 或 URL 徽章包。</sub>

---

## ✨ 核心特性

### 1. 液态玻璃美学与沉浸交互
- **Liquid Glass 实时折射磨砂**：基于 `kyant0/backdrop` 打造半透明浮动底栏、胶囊控件、切核面板与弹窗。
- **海报氛围动态取色（`PosterAmbient`）**：自动提取当前海报主色并平滑融入背景与详情页头图，首页进入详情页直接继承已调色调色板，视觉过渡自然连贯。
- **高清全屏轮播 & 静默自动换批**：支持竖屏/宽屏高清海报加载与多源评分渐进预取，停留满 **10 分钟自动静默切换下一批**，文字与 Logo 固定槽位避免闪烁跳动。
- **一镜到底飞行转场（`ContainerTransform`）**：首页海报至详情页头图无缝衔接缩放与羽化过渡。
- **自定义徽章包**：内置原创矢量「极简纯色」与「棱镜默认 / 极简磨砂」徽章，支持导入本地 `.zip` 或远程 URL 自定义徽章包。

### 2. Media3 + libmpv 双内核与画质增强
- **智能路由 + 播放中无缝热切换**：`DualEngineController` 支持**自动决策**、**锁定 ExoPlayer (Media3)**、**锁定 MPV (libmpv)** 三档策略，观影途中即可热切换并延续播放进度。
- **杜比视界 & HDR 兼容策略**：支持 **Dolby Vision P5 / P8 RPU 解析**（`DolbyVisionRpuParser` / `DvP5RpuSurface`）及「**优先 HDR10**」兼容基础层策略（P5 保留杜比处理，P8 实际传递特性以片源为准）。
- **Anime4K 实时超分与着色器**：内置 10 组 Anime4K GLSL 着色器与水平镜像着色器，搭配 `libmpv` 实现动漫及低分辨率片源实时增强。
- **蓝光 ISO 免解压直播**：通过 `UdfIsoParser`、`IsoMagicProbe` 与 `LocalIsoHttpProxy` 实现局域网/远程蓝光原盘 ISO 直接解析播放。
- **实时诊断 HUD（`DiagnosticsHud`）**：查看当前内核、帧率、码率、编码、分辨率、硬件解码状态与轨道信息，排查疑难片源更直观。

### 3. 全链路观影辅助体验
- **多源弹幕引擎**：自动匹配剧集弹幕，内置**简繁自动转换**（`TraditionalToSimplified`）与**屏蔽词编辑器**（`BlockWordEditor`），支持密度、字号、透明度与显示区域自定义。
- **字幕与轨道记忆**：支持在线字幕搜索（`OnlineSubtitleProvider`）、外挂字幕加载、样式与位置调整，并按剧集自动记忆首选音轨与字幕轨（`SeriesTrackPrefs`）。
- **片头/片尾跳过 & Trickplay 预览**：支持片头/片尾跳过（`SkipSegmentProvider`）及进度条拖动预览缩略图（`TrickplayProvider`）。
- **离线下载与 STRM 302 断点续传**：前台服务（`PrismDownloadService`）管理多任务下载，支持 **HTTP `Range` 206 断点续传**与跨域 302 重定向自动剥离 `Authorization` 鉴权头。
- **系统集成与本地播放**：绑定系统 `MediaSession` 媒体控制（播放/暂停/定位/快进快退），提供系统无线显示投屏入口，并支持从文件管理器 `ACTION_VIEW`（`content://` 临时授权）直接打开本地视频。

### 4. 多服务器媒体库、追剧日历与观影统计
- **多源媒体库接入**：支持 **Emby / Jellyfin**（及可选配置的飞牛影视客户端），实时显示线路延迟与片库数量，搭配首页快照秒开缓存（`HomeSnapshotCache`）。
- **多源聚合评分**：集成 **TMDB、IMDb / MDBList 与豆瓣评分**；豆瓣默认通过**免 Cookie 移动端公共接口**查询，限流时可在设置中选填个人浏览器 Cookie。
- **追剧日历与开播提醒**：自动过滤已完结旧剧与电影，按「即将播出 → 近期刚播 → 已订阅连载 → 服务器连载」智能排序并支持开播通知提醒（`SubscriptionNotificationHelper`）。
- **观影统计与配置备份**：提供累计时长、连续观影天数、每日趋势、电影/剧集占比与时段分布统计；支持配置导出/导入（默认仅导出白名单偏好，完整备份需显式确认）。

---

## ⚖️ Media3 + libmpv 双内核

| 能力维度 | Media3 (ExoPlayer) | libmpv |
| :--- | :--- | :--- |
| **定位优势** | 移动端低功耗硬解、快速起播 | 全封装格式兼容、画质增强与深度定制 |
| **解码扩展** | Jellyfin `media3-ffmpeg-decoder` | 原生 FFmpeg / libmpv 解码管线 |
| **字幕渲染** | `ass-media` 特效字幕 + 标准字幕 | 完整 `libass` 复杂特效渲染 |
| **画质增强** | 系统 HDR / 杜比硬解路径 | **Anime4K GLSL 实时超分**、水平镜像、色调映射 |
| **蓝光 / 复杂源** | 配合本地 HTTP 代理常规流 | 原生适应复杂封装与多音轨/字幕场景 |
| **运行态切换** | 支持经 `DualEngineController` 与 `libmpv` 无缝热切换 | 支持经 `DualEngineController` 与 `Media3` 无缝热切换 |

<details>
<summary><b>展开查看内置 GLSL 着色器清单（共 11 个）</b></summary>

- `Anime4K_AutoDownscalePre_x2.glsl`
- `Anime4K_AutoDownscalePre_x4.glsl`
- `Anime4K_Clamp_Highlights.glsl`
- `Anime4K_Restore_CNN_M.glsl`
- `Anime4K_Restore_CNN_S.glsl`
- `Anime4K_Restore_CNN_Soft_M.glsl`
- `Anime4K_Restore_CNN_VL.glsl`
- `Anime4K_Upscale_CNN_x2_M.glsl`
- `Anime4K_Upscale_CNN_x2_S.glsl`
- `Anime4K_Upscale_Denoise_CNN_x2_M.glsl`
- `Prism_HFlip.glsl`（水平镜像）

> 着色器保留原始开源文件头与许可声明（参见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)）。

</details>

---

## 🏗️ 架构概览

```mermaid
flowchart LR
    subgraph Sources["媒体与元数据层"]
        S1["Emby / Jellyfin\n(可选飞牛影视)"]
        S2["本地视频 / 蓝光 ISO\n(ACTION_VIEW · UDF)"]
        S3["TMDB · 豆瓣 · IMDb\n在线字幕 · 弹幕源"]
    end

    subgraph Core["核心服务层"]
        C1["ServerVault\n(Android Keystore 加密)"]
        C2["RatingProvider\n& HomeSnapshotCache"]
        C3["PrismDownloadManager\n(Range 206 · STRM 302)"]
        C4["追剧日历 · 观影统计\n& 备份迁移"]
    end

    subgraph Engine["双内核播放层"]
        E0["DualEngineController\n(智能路由 · 无缝热切换)"]
        E1["Media3 / ExoPlayer\n(FFmpeg + ass-media)"]
        E2["libmpv\n(Anime4K + DV RPU)"]
    end

    subgraph UI["表现层"]
        U1["Jetpack Compose\n+ Liquid Glass 折射磨砂"]
        U2["PosterAmbient 动态取色\n+ ContainerTransform 转场"]
        U3["DanmakuOverlay\n+ DiagnosticsHud"]
    end

    S1 --> C1
    S2 --> E0
    S3 --> C2
    S1 --> C3
    S3 --> C4
    C1 --> E0
    C2 --> UI
    C3 --> E0
    C4 --> UI
    E0 --> E1
    E0 --> E2
    E1 --> UI
    E2 --> UI
```

---

## 📦 下载与安装

- **首次使用**：默认浅色冰雾。未添加服务器时，首页提供四幅离线示例插画，可以直接添加媒体服务器或选择本地视频。示例不包含可播放的影片。
- **版本更新**：启动后通过 GitHub 公共 API 检查最新稳定版。可选择下次启动提醒、跳过此版、立即更新或使用系统下载管理器后台下载。请求不携带媒体服务器地址、账号、令牌或观看历史。在「设置 → 高级 → 关于棱镜」可手动检查，包括已跳过的版本。国内加速检查和下载仅在用户主动选择时通过第三方 [GH-Proxy](https://gh-proxy.com/docs/github-accelerator) 访问公开版本信息和 APK。下载后请对照 GitHub 官方发布页的 SHA-256，再自行确认安装。
- **正式安装包**：前往 [GitHub Releases](https://github.com/wenjiu20/PrismPlayer/releases) 下载 `PrismPlayer-v*-arm64-v8a.apk`（附 `.sha256` 校验文件）。
- **环境要求**：Android 8.0+（API 26），当前仅提供 `arm64-v8a` 构建。
- **签名提示**：GitHub Actions 发布的安装包采用独立正式签名；若此前安装过本地测试签名包，首次切换需先备份配置后卸载旧包再安装。

---

## 🛠️ 源码构建

环境要求：**JDK 17**、**Android SDK 36**、**Gradle Wrapper**（仓库内置）。

**Windows**
```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug --no-daemon
```

**Linux / macOS**
```bash
sh gradlew testDebugUnitTest lintDebug assembleDebug --no-daemon
```

调试 APK 输出路径：`app/build/outputs/apk/debug/`。

### 可选配置与自动发版
- **标准构建无需私有配置**。如需接入飞牛影视，仅使用有权限分发到客户端的参数 `FEINIU_API_KEY` 与 `FEINIU_SIGN_SECRET`（通过环境变量或本机 `prism-private.properties` 提供）。客户端可被读取，切勿填入服务端机密。
- **Release 签名**：默认构建为无签名 `app-release-unsigned.apk`。本地正式签名通过环境变量提供 `PRISM_STORE_FILE`、`PRISM_STORE_PASSWORD`、`PRISM_KEY_ALIAS`、`PRISM_KEY_PASSWORD`（签名文件请保存在仓库外）。
- **GitHub Actions 自动发版**：已配置 `.github/workflows/release.yml`——推送 `v*` 标签或手动运行 `Release APK` workflow 即可云端自动测试、Lint、编译签名并发布至 Releases。

---

## 🔒 安全与隐私

- **凭据加密保护**：服务器列表采用 **Android Keystore（AES/GCM/NoPadding）** 加密存储（`ServerVault`）；其他偏好与历史保存在应用私有目录，建议优先使用 HTTPS。
- **导出与备份**：默认配置导出仅包含白名单偏好设置；完整备份是包含账号授权信息的明文文件，需弹窗显式确认后导出，请妥善保管。
- **贡献指引**：提交 Issue / PR 前请说明复现步骤、设备型号、Android 版本与所用内核，并附上脱敏日志与测试结果；请勿提交凭据、真实服务器地址、私人截图或无权分发的素材。

---

## 🙏 开源致谢

PrismPlayer 站在以下优秀开源项目与社区的肩膀上，特此致谢：

| 项目 | 作用 | 协议 |
| :--- | :--- | :--- |
| [AndroidX Media3](https://github.com/androidx/media) | ExoPlayer 播放引擎与媒体会话基础 | Apache-2.0 |
| [jellyfin-androidx-media](https://github.com/jellyfin/jellyfin-androidx-media) | `media3-ffmpeg-decoder` 音频/软解扩展 | GPL-3.0 |
| [libmpv-android](https://github.com/jarnedemeulemeester/libmpv-android) | Android 平台 `libmpv` 集成封装 | MIT（含原生库 GPL/LGPL） |
| [mpv](https://github.com/mpv-player/mpv) / [FFmpeg](https://github.com/FFmpeg/FFmpeg) / [libass](https://github.com/libass/libass) | 原生解码、色调映射与复杂字幕渲染核心 | GPL / LGPL / ISC |
| [ass-media](https://github.com/peerless2012/ass-media) | Media3 ASS/SSA 特效字幕渲染 | MIT |
| [AndroidLiquidGlass (`backdrop`)](https://github.com/Kyant0/AndroidLiquidGlass) | Jetpack Compose 液态玻璃折射磨砂效果 | Apache-2.0 |
| [Anime4K](https://github.com/bloc97/Anime4K) | 实时动漫超分与画质增强 GLSL 着色器 | MIT / Unlicense |
| [Coil](https://github.com/coil-kt/coil) / [OkHttp](https://github.com/square/okhttp) | 图片缓存加载与网络请求栈 | Apache-2.0 |
| [Jetpack Compose](https://developer.android.com/compose) / [Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines) | 现代声明式 UI 与异步并发框架 | Apache-2.0 |

完整依赖清单、精确版本与原生库对应源码说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

> Emby、Jellyfin、Dolby Vision、IMDb、TMDB、豆瓣等名称均归各自权利人所有。本项目为独立开源项目，未取得任何第三方品牌的背书。

---

## 📄 开源许可

```text
SPDX-License-Identifier: GPL-3.0-or-later
```

由于本项目集成并分发了遵循 GPL-3.0 的 `org.jellyfin.media3:media3-ffmpeg-decoder` 等组件，PrismPlayer 原创代码统一依照 **GNU 通用公共许可证第 3 版或任何后续版本（GPL-3.0-or-later）** 发布，不提供任何担保。详见 [LICENSE](LICENSE) 与 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
