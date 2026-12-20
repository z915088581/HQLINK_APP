# ---- 红旗LINK 混淆保留规则 ----
# JS 桥：@JavascriptInterface 方法名不能被混淆/删除
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.hqzl.car.HQBridge { *; }
# hqapi.jar：Api / Updater / ApkProvider / ScanActivity / QRCodeUtil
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
