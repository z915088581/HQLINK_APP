# ---- 红旗LINK 混淆保留规则 ----
# 原生 Java 入口和辅助组件
-keep class com.hqzl.car.Api { *; }
-keep class com.hqzl.car.Api$* { *; }
-keep class com.hqzl.car.Updater { *; }
-keep class com.hqzl.car.Updater$* { *; }
-keep class com.hqzl.car.QRCodeUtil { *; }
-keep class com.hqzl.car.ScanActivity { *; }
-keep class com.hqzl.car.ApkProvider { *; }
# zxing（QRCodeUtil 用到）
-dontwarn java.awt.**
-dontwarn org.slf4j.**
-dontwarn javax.naming.**
# okhttp
-dontwarn okhttp3.**
-dontwarn okio.**
