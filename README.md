# 红旗LINK（HongqiLINK）

一个面向红旗 H5 车主的非官方 Android 客户端开源项目：把官方 App 里分散的车辆状态、车控、服务预约、保养记录、周边门店与用车工具，整合成一个更轻、更顺手的车机互联界面。

本分支只保留原生 Jetpack Compose 界面。旧版经典主题、JS 桥接和仅在经典界面提供的 2D/2.5D/3D 展台与车漆交互不再随 APK 提供；原生界面的车辆图片与主题预览仍可用。已有的经典主题选择会自动迁移到内置「通透天空」，不清除账号或其他应用数据。

> 本项目为非官方开源项目，与一汽红旗无隶属或合作关系。所有商标、车型名称归其权利人所有。


## 功能

- 车辆状态：车门、车锁、车窗、天窗、后备箱、胎压、油量、续航、位置等
- 车控：解闭锁、寻车、空调、车窗/天窗/后备箱控制等（以官方接口权限为准）
- **多主题系统**：共 46 套 Compose 主题
  - 46 套 Compose 原生主题：曜石玻璃、通透天空、杂志奢享、天空·海岸、晨曦云海、城市霓虹、瑞士极简、曜石极光、极简雪原、黑金展厅、杂志·留白/拼贴/立轴/夜宴、晴空·车门/控制/数据/保养/服务、暮色·车况/解锁/我的/档案，以及概念 A–P 系列
  - 云端主题商店：在线拉取主题清单与背景/缩略图，本地缓存；主题交互动画、Dock 选中无色处理、导航栏展开动画
- **真实数据优先**：登录后时间/日期、车况、车辆位置、地图位置、车型/车牌、驾驶数据等按账号实时获取；未登录时保留本地演示数据，并在关于页标注“本地模拟数据，仅用于体验”
- 账号：官方短信验证码登录、扫码/同步码导入登录态、本机/多设备登录态同步、退出登录二次确认、生物识别
- 服务：服务预约、服务权益、服务记录、保养计划、附近门店
- 用车工具：保险到期提醒、保养提醒、违章/年检等常用入口
- 在线更新：检查更新、下载 APK、唤起系统安装器

## 技术栈

- 界面：Kotlin + Jetpack Compose（Material 3）+ Android View/XML 传统页面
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
│     │  └─ HqNative.kt / ProfileUi.kt / Updater.java / ScanActivity.java 等
│     ├─ res/                     # 原生资源与布局
│     └─ assets/
│        ├─ themes/bg 与 themes/thumb # 内置默认主题
│        └─ www/img/              # 原生主题共用车型图片
├─ cloud/
│  └─ themes/                     # 云端主题完整资源（见下）
│     ├─ themes.json              # 46 套主题清单（id / name / dark / accent）
│     ├─ bg/<id>.jpg              # 主题背景图（46 张）
│     └─ thumb/<id>.jpg           # 主题商店缩略图（46 张）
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
   - `bg/<id>.jpg`：主题背景图，用于在线主题的背景（Compose 端按需拉取并缓存）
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

环境要求：Android Studio / JDK 17 / Android SDK 35（含 Build Tools 35.0.0）、Python 3、Rustup（Cargo 必须在 PATH）、Android NDK 28.2.13676358（r28c）。Gradle Wrapper 固定为 8.9，Rust 工具链固定为 1.85.1。

首次构建，用 SDK Manager 安装该版本 NDK（或 `sdkmanager "ndk;28.2.13676358"`），设置 `ANDROID_HOME`；也可以用 `ANDROID_NDK_HOME` 明确指定 NDK 目录。安装 Rust 工具链及 Android 目标：

```bash
rustup toolchain install 1.85.1 --profile minimal
rustup target add --toolchain 1.85.1 aarch64-linux-android armv7-linux-androideabi i686-linux-android x86_64-linux-android
```

```bash
# 1. 在 local.properties 配置 Android SDK 路径（本地文件，不入库）
# sdk.dir=/path/to/Android/Sdk

# 2. 构建（release 默认未签名，可直接用 debug 构建；签名请配置自己的 keystore）
./gradlew :app:assembleDebug
# Windows: gradlew.bat :app:assembleDebug
# 静态检查报告：./gradlew :app:lintDebug
```

生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。用 `python3 tools/check_native_apk.py app/build/outputs/apk/release/app-release-unsigned.apk` 检查经收缩的发布包没有经典网页资源和 WebView 类型。检查未收缩的 Debug 包时，加 `--debug-dexdump <SDK 的 dexdump 路径>`；该模式只允许 AndroidX 自带的地址识别兼容调用，不允许 WebView 界面。

说明：Java 源码（`Api.java`、`Updater.java` 等）已直接放在 `app/src/main/java/com/hqzl/car/` 随 Gradle 一起编译，不再依赖预编译的 `hqapi.jar`。

### Rust 应用核心

`native/theme-core/` 校验并规范化主题清单，经 JNI 一次性返回结果给 Compose。Rust 还负责主题分类、图片采样倍率、返回优先级、下载大小单位和本地更新状态流转。Kotlin 仍负责 Compose、磁盘缓存、HTTP 请求、Bitmap 解码和安装器调用。账号、车辆接口和平台校验未改，详见 [重构边界与验收](docs/rust-app-core.md)。缺少动态库时仍能显示内置主题，并在主题商店显示错误，不覆盖已有缓存。清单使用标准 UTF-8 JSON（兼容 UTF-8 BOM）；不再接受无引号键名等非标准 JSON 写法。

```bash
./gradlew :app:verifyRustCore
# :app:check 也会执行上面的主机回归。
# 仅运行 Rust 单测：(cd native/theme-core && cargo test --locked)
```

`:app:assembleDebug` 和 `:app:assembleRelease` 都会为 arm64-v8a、armeabi-v7a、x86、x86_64 编译并打包 Rust 动态库，不需要提交二进制库。Release 检查核对四种 ELF 架构、JNI 桥名和实际导出符号。[最低版本 Release 实测](docs/rust-app-core.md#统一回归与-android-80-release-实测)另外验证 Android 8.0 上的直接 JNI。

### 客户端证书

登录与车辆接口依赖 `app/src/main/assets/client.p12`。出于安全与版权考虑，开源仓库不附带该文件；请自行使用合法途径提供的证书放入该路径，并在 `Api.java` 中调整证书密码（如有差异，当前默认 `P12_PASS`）。

### 自建后端

如需启用原生界面中的在线反馈，请配置项目的独立后端；本仓库没有部署该后端。

## 原生性能与更新缓存

- 主题商店按视口构建列表；图片在后台采样解码，两路并发，并使用 8 MiB 共享位图缓存。已有主题清单先离线显示，云端成功刷新后自动更新。 远端清单至少要有一个不同于内置默认主题的有效条目；不完整响应不会替换旧清单。主题条目可选填 `assetVersion`（1–64 个字母、数字、点、下划线或连字符，首字符是字母或数字），替换相同 ID 的壁纸或缩略图时递增。手动刷新也会重新请求当前图片；离线或新图校验失败时继续显示旧图。
- 下载单包限制 128 MiB，暂存目录限制 384 MiB，并预留设备存储空间。取消尚未交给安装器的更新时清理文件；已交给安装器的包保留一段时间，避免安装过程中失效。
- 重启后可以恢复已核验的待安装更新，恢复时不会自动弹出安装器。暂时读取失败时保留记录并显示重试入口；确认未唤起安装器时，撤回本次安装包保留标记。候选 APK 若要求更高 Android 版本会在下载校验阶段提示。
- `./gradlew :app:assembleRelease` 自动对生成的 APK 执行严格的无 WebView 检查；可单独运行 `:app:verifyNativeRelease`。需安装 Python 3；如命令名不同，设置 `HQLINK_PYTHON`。

## 配置与隐私

- 本分支沿用原生应用的本地账户偏好，不因迁移经典主题而清除。
- 更新下载只使用 HTTPS；用户确认的版本号和地址一并绑定，授权返回后安装同一个已核验的暂存包。
- 更新包需和当前安装版本使用同一签名；调试包不能覆盖不同签名的正式包。

## 开源协议

除非另有说明，本项目源码采用 [MIT License](LICENSE) 开源。

- 原生界面沿用的车型图片和主题背景、缩略图不在 MIT 授权范围内，详见 `NOTICE`。
- 第三方库 Jetpack Compose、OkHttp、ZXing 遵循各自许可证

## 免责声明

本项目仅用于学习、研究与个人用车辅助，不得用于商业用途或非法用途。使用本项目产生的一切后果由使用者自行承担；车辆远程控制功能存在风险，请在确保安全的前提下使用。