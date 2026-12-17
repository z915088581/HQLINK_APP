# 红旗LINK（HongqiLINK）

一个面向红旗 H5 车主的非官方 Android 客户端开源项目：把官方 App 里分散的车辆状态、车控、服务预约、保养记录、周边门店与用车工具，整合成一个更轻、更顺手的车机互联界面。

> 本项目为非官方开源项目，与一汽红旗无隶属或合作关系。所有商标、车型名称归其权利人所有。


## 预览

![预览图](docs/cover.jpg)

| 2D 爱车页 | 2.5D 白底棚拍 | 3D 黑色方格展台 |
| --- | --- | --- |
| ![2D](docs/preview-2d.jpg) | ![2.5D](docs/preview-25d.jpg) | ![3D](docs/preview-3d.jpg) |

## 软件界面预览

![软件界面](docs/screens.jpg)

| 爱车 · 3D 方格展台 | 全部车控 | 服务 | 我的 |
| --- | --- | --- | --- |
| ![爱车](docs/screens/home.jpg) | ![车控](docs/screens/control.jpg) | ![服务](docs/screens/service.jpg) | ![我的](docs/screens/mine.jpg) |

## 功能

- 车辆状态：车门、车锁、车窗、天窗、后备箱、胎压、油量、续航、位置等
- 车控：解闭锁、寻车、空调、车窗/天窗/后备箱控制等（以官方接口权限为准）
- 爱车展台：2D 静态图 / 2.5D 白底棚拍展台 / 3D 黑色方格展台；3D 支持主题车漆、反照率风格
- 服务：服务预约、服务权益、服务记录、保养计划、附近门店
- 用车工具：保险到期提醒、保养提醒、违章/年检等常用入口
- 账号：官方短信验证码登录、扫码/同步码导入登录态、服务器时钟校准

## 技术栈

- Android 原生桥接：Java + OkHttp（`app/src/main/java/com/hqzl/car/`）
- 前端界面：WebView + 原生 JS/CSS（`app/src/main/assets/www/`）
- 3D 展台：Three.js + GLTFLoader + `h5.glb`
- 2.5D 展台：Three.js 白底实时棚拍渲染
- 城市数据：`www/cities.js`（官方省市树）

## 目录结构

```
HongqiCar/
├─ app/
│  ├─ build.gradle
│  ├─ libs/                 # 本地依赖（ZXing core）
│  └─ src/main/
│     ├─ java/com/hqzl/car/ # Api / MainActivity / Updater / ScanActivity 等
│     ├─ res/               # 原生布局与资源
│     └─ assets/
│        ├─ client.p12      # 官方接口客户端证书（开源仓库不提供，需自备）
│        └─ www/            # WebView 前端（app.js / style.css / car3d.js 等）
├─ build.gradle
├─ settings.gradle
└─ gradle.properties
```

## 构建

环境要求：Android Studio / JDK 17 / Gradle 8.7+ / Android SDK 35。

```bash
# 1. 在 local.properties 配置 Android SDK 路径（本地文件，不入库）
# sdk.dir=/path/to/Android/Sdk

# 2. 配置签名（可选，release 默认未签名，可直接用 debug 构建）
gradle -p HongqiLINK-open assembleDebug
```

生成的 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

### 客户端证书

登录与车辆接口依赖 `app/src/main/assets/client.p12`。出于安全与版权考虑，开源仓库不附带该文件；请自行使用合法途径提供的证书放入该路径，并在 `Api.java` 中调整证书密码（如有差异）。

## 配置与隐私

- 开源版本已移除个人手机号、VIN、账号 ID、签名密码、本地 SDK 路径等敏感信息
- 登录态与车辆数据保存在本机 SharedPreferences / localStorage，不会上传到第三方服务器
- 接口均直连官方域名（`fawtsp-appgw.faw.cn`、`hqapp.faw.cn`），本项目不提供任何代理服务器

## 开源协议

除非另有说明，本项目源码采用 [MIT License](LICENSE) 开源。

- `app/src/main/assets/www/h5.glb`、`app/src/main/assets/www/car360/`、`app/src/main/assets/www/paint_mask.png` 等车型/实拍渲染素材仅用于学习交流，版权归原作者或权利人所有，不在 MIT 协议覆盖范围内（详见 `NOTICE`）
- 第三方库 Three.js、GLTFLoader、OkHttp、ZXing 遵循各自许可证

## 免责声明

本项目仅用于学习、研究与个人用车辅助，不得用于商业用途或非法用途。使用本项目产生的一切后果由使用者自行承担；车辆远程控制功能存在风险，请在确保安全的前提下使用。
