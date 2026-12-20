# 红旗LINK（HongqiLINK）

一个面向红旗 H5 车主的非官方 Android 客户端开源项目：把官方 App 里分散的车辆状态、车控、服务预约、保养记录、周边门店与用车工具，整合成一个更轻、更顺手的车机互联界面。

当前开源版本为 Compose 重构后的 V2（v0.0.0.180）：原生 Jetpack Compose 主题 + 经典 WebView 主题双引擎，包含完整的本地源码与**云端主题资源**。

> 本项目为非官方开源项目，与一汽红旗无隶属或合作关系。所有商标、车型名称归其权利人所有。


## 预览

![预览图](docs/cover.jpg)

| 2D 爱车页 | 2.5D 白底棚拍 | 3D 黑色方格展台 |
| --- | --- | --- |
| ![2D](docs/preview-2d.jpg) | ![2.5D](docs/preview-25d.jpg) | ![3D](docs/preview-3d.jpg) |

## 软件界面预览

![软件界面](docs/screens.jpg)

| 爱车 · 3D 方格展台 | 全部车控 | 服务 | 我的 |
| --- | --- | --- |
| ![爱车](docs/screens/home.jpg) | ![车控](docs/screens/control.jpg) | ![服务](docs/screens/service.jpg) | ![我的](docs/screens/mine.jpg) |

## 功能

- 车辆状态：车门、车锁、车窗、天窗、后备箱、胎压、油量、续航、位置等
- 车控：解闭锁、寻车、空调、车窗/天窗/后备箱控制等（以官方接口权限为准）
- **多主题系统**：共 50 套主题
  - 4 套经典 WebView 主题：经典 v162·首页 / 数据 / 服务 / 我的
  - 46 套 Compose 原生主题：曜石玻璃、通透天空、杂志奢享、天空·海岸、晨曦云海、城市霓虹、瑞士极简、曜石极光、极简雪原、黑金展厅、杂志·留白/拼贴/立轴/夜宴、晴空·车门/控制/数据/保养/服务、暮色·车况/解锁/我的/档案，以及概念 A–P 系列
  - 云端主题商店：在线拉取主题清单与背景/缩略图，本地缓存；主题交互动画、Dock 选中无色处理、导航栏展开动画
- **真实数据优先**：登录后时间/日期、车况、车辆位置、地图位置、车型/车牌、驾驶数据等按账号实时获取；未登录时保留本地演示数据，并在关于页标注“本地模拟数据，仅用于体验”
- 账号：官方短信验证码登录、扫码/同步码导入登录态、本机/多设备登录态同步、退出登录二次确认、生物识别
- 爱车展台（经典主题）：2D 静态图 / 2.5D 白底棚拍展台 / 3D 黑色方格展台，支持主题车漆
- 服务：服务预约、服务权益、服务记录、保养计划、附近门店
- 用车工具：保险到期提醒、保养提醒、违章/年检等常用入口
- 在线更新：检查更新、下载 APK、唤起系统安装器

## 技术栈

- 界面：Kotlin + Jetpack Compose（Material 3）+ Android View/XML 传统页面
- 经典主题：WebView + 原生 JS/CSS + Three.js（GLTFLoader、`h5.glb`）
- 网络：OkHttp 4 + 原生 `HttpURLConnection`
- 登录与签名：Java 实现的官方网关直连（mTLS + 动态签名 + 短信验证码）
- 扫码：ZXing core

## 目录结构

```
HongqiLINK-open/
├─ app/
│  ├─ build.gradle
│  ├─ proguard-rules.pro
│  ├─ libs/                       # 本地依赖（ZXing core）
│  └─ src/main/
│     ├─ java/com/hqzl/car/       # Kotlin + Java 全部源码
│     │  ├─ ComposeMainActivity.kt    # Compose 主界面 / 关于页 / 底部导航
│     │  ├─ ThemeHomes*.kt            # 46 套 Compose 主题界面实现
│     │  ├─ ThemeData.kt              # 主题清单拉取、背景/缩略图加载、在线更新
│     │  ├─ CarData.kt                # 登录账号真实车况/位置/驾驶数据层
│     │  ├─ HQBridge.kt / HqNative.kt / SyncUi.kt / ProfileUi.kt / HqDialogs.kt
│     │  └─ Api.java / MainActivity.java / Updater.java / ScanActivity.java 等
│     ├─ res/                     # 原生资源与布局
│     └─ assets/
│        ├─ classic/www/          # 经典 WebView 前端（app.js / style.css / car3d.js / h5.glb / car360 等）
│        ├─ themes/thumb/         # 4 套经典主题的本地缩略图
│        └─ www/img/              # 经典页共用图片
├─ cloud/
│  └─ themes/                     # 云端主题完整资源（见下）
│     ├─ themes.json              # 50 套主题清单（id / name / dark / accent）
│     ├─ bg/<id>.jpg              # 主题背景图（50 张）
│     └─ thumb/<id>.jpg           # 主题商店缩略图（50 张）
├─ docs/                          # 预览图
├─ build.gradle
├─ settings.gradle
└─ gradle.properties
```

## 云端主题（已随仓库提供）

云端主题由两部分组成，开源仓库均已包含：

1. **主题界面源码**：`app/src/main/java/com/hqzl/car/ThemeHomes.kt`、`ThemeHomes2.kt`、`ThemeHomes3.kt`、`ThemeHomes4.kt`，以及主题框架 `ThemeData.kt`、`ThMotion.kt`、`ComposeMainActivity.kt`。
2. **主题云端资源**：`cloud/themes/`
   - `themes.json`：主题清单，字段 `id`、`name`、`dark`、`accent`
   - `bg/<id>.jpg`：主题背景图，用于非经典主题的背景（Compose 端按需拉取并缓存）
   - `thumb/<id>.jpg`：主题商店列表缩略图

### 自建云端主题

`cloud/themes/` 是可直接部署到任意静态托管（GitHub Pages / Cloudflare Pages / Surge / Nginx 等）的目录，保持 `themes.json`、`bg/`、`thumb/` 的相对位置即可。部署后修改 `ThemeData.kt` 中的两个常量：

```kotlin
const val THEME_MANIFEST_URL = "https://你的域名/themes/themes.json"
const val THEME_BASE_URL = "https://你的域名/themes"
```

应用内在线更新地址同样可改：`Updater.java` 的 `MANIFEST_URL`，清单格式见 `cloud/update.json.example`。APK 下载地址必须使用 HTTPS；包名、版本号和当前安装的签名均需匹配更新要求。用调试签名安装的副本不能覆盖安装不同签名的正式包。

> 说明：`cloud/themes/` 下的背景与缩略图仅作为界面演示/学习素材，版权归原权利人所有，不在 MIT 协议覆盖范围内（见 `NOTICE`）。

## 构建

环境要求：Android Studio / JDK 17 / Android SDK 35（含 Build Tools 35.0.0）。仓库的 Gradle Wrapper 固定为 8.9。

```bash
# 1. 在 local.properties 配置 Android SDK 路径（本地文件，不入库）
# sdk.dir=/path/to/Android/Sdk

# 2. 构建（release 默认未签名，可直接用 debug 构建；签名请配置自己的 keystore）
./gradlew :app:assembleDebug
# Windows: gradlew.bat :app:assembleDebug
# 静态检查报告：./gradlew :app:lintDebug
```

生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

说明：Java 源码（`Api.java`、`MainActivity.java`、`Updater.java` 等）已直接放在 `app/src/main/java/com/hqzl/car/` 随 Gradle 一起编译，不再依赖预编译的 `hqapi.jar`。

### 客户端证书

登录与车辆接口依赖 `app/src/main/assets/client.p12`。出于安全与版权考虑，开源仓库不附带该文件；请自行使用合法途径提供的证书放入该路径，并在 `Api.java` 中调整证书密码（如有差异，当前默认 `P12_PASS`）。

### 自建后端

开源版本已移除个人服务器地址。在线反馈广场、停车照片云端存储等功能需要一个你自己的后端：

- `app/src/main/java/com/hqzl/car/HQBridge.kt` 中的 `FEEDBACK_BASE`
- `app/src/main/java/com/hqzl/car/MainActivity.java` 中 `feedbackHttp()` 的地址
- `app/src/main/assets/classic/www/app.js` 中的 `FB_API_BASE`

默认均为占位地址 `https://feedback.example.com/hqapi`，不部署后端时仅这些云端功能不可用，不影响车辆状态、车控与主题功能。

## 配置与隐私

- 开源版本已移除个人手机号、VIN、账号 ID、签名密码、本地 SDK 路径、个人服务器地址等敏感信息
- 登录态与车辆数据保存在本机 SharedPreferences / localStorage，不会上传到第三方服务器
- 官方接口均直连官方域名（`fawtsp-appgw.faw.cn`、`hqapp.faw.cn`），本项目不提供任何代理服务器

## 开源协议

除非另有说明，本项目源码采用 [MIT License](LICENSE) 开源。

- `app/src/main/assets/classic/www/h5.glb`、`app/src/main/assets/classic/www/car360/`、`app/src/main/assets/classic/www/paint_mask.png`、`app/src/main/assets/classic/www/paint/`、`cloud/themes/bg/`、`cloud/themes/thumb/` 等车型/渲染/主题视觉素材仅用于学习交流，版权归原作者或权利人所有，不在 MIT 协议覆盖范围内（详见 `NOTICE`）
- 第三方库 Jetpack Compose、Three.js、GLTFLoader、OkHttp、ZXing 遵循各自许可证

## 免责声明

本项目仅用于学习、研究与个人用车辅助，不得用于商业用途或非法用途。使用本项目产生的一切后果由使用者自行承担；车辆远程控制功能存在风险，请在确保安全的前提下使用。