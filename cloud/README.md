# 云端主题资源（themes）

本目录为红旗LINK主题商店的云端资源，完整对应应用内 50 套主题：

- `themes.json`：主题清单（`id` / `name` / `dark` / `accent`），应用启动主题商店时拉取
- `bg/<id>.jpg`：主题背景图，非经典主题首页/页面背景按需加载
- `thumb/<id>.jpg`：主题商店缩略图

各主题的界面实现源码在应用工程中：`app/src/main/java/com/hqzl/car/ThemeHomes*.kt` 与 `ThemeData.kt`。

## 自托管

把 `themes/` 目录整体上传到任意静态站点，保证 `themes/<id>/...` 相对结构不变，然后修改：

`app/src/main/java/com/hqzl/car/ThemeData.kt`

```kotlin
const val THEME_MANIFEST_URL = "https://你的域名/themes/themes.json"
const val THEME_BASE_URL = "https://你的域名/themes"
```

之后重新构建 APK 即可从你的站点加载主题。应用会把清单缓存在本地 `files/theme_cache/themes.json`，断网时优先使用缓存清单。

> 主题背景与缩略图仅作为演示/学习素材，版权归原权利人所有，不在 MIT License 覆盖范围内。