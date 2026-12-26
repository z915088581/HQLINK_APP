# ---- 红旗LINK R8 / 深混淆规则 ----
# 仅保留 JNI 导出符号依赖的类和方法名；业务类（Api/Updater/QRCodeUtil 等）不再保留。
-keep class com.hqzl.car.RustThemeManifest {
    static native byte[] normalize(byte[]);
}
-keep class com.hqzl.car.RustAppCore {
    static native <methods>;
}

-allowaccessmodification
-repackageclasses 'a'
-obfuscationdictionary obfuscation-dictionary.txt
-classobfuscationdictionary obfuscation-dictionary.txt
-optimizationpasses 5

# Release 构建去除全部日志调用与异常细节输出。
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
    public static *** wtf(...);
    public static int println(...);
}

# zxing（QRCodeUtil 用到）
-dontwarn java.awt.**
-dontwarn org.slf4j.**
-dontwarn javax.naming.**
# okhttp
-dontwarn okhttp3.**
-dontwarn okio.**