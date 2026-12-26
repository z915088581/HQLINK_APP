package com.hqzl.rustsmoke;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Build;
import android.os.Bundle;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Lives only in the SDK-built test APK, not in HQLINK's Release sources. */
public final class ReleaseRustSmoke extends Instrumentation {
    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        start();
    }

    private static void demand(boolean condition, String what) {
        if (!condition) throw new AssertionError(what);
    }

    private static Object nativeCall(Class<?> bridge, String name, Class<?>[] types,
                                     Object... values) throws Exception {
        Method method = bridge.getDeclaredMethod(name, types);
        int flags = method.getModifiers();
        demand(Modifier.isNative(flags) && Modifier.isStatic(flags), name + " is not direct static JNI");
        method.setAccessible(true);
        return method.invoke(null, values);
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            Context target = getTargetContext();
            demand("com.YUMI.hqlink".equals(target.getPackageName()), "unexpected target package");
            ApplicationInfo app = target.getApplicationInfo();
            demand((app.flags & ApplicationInfo.FLAG_DEBUGGABLE) == 0, "Debug APK cannot satisfy Release smoke");
            demand(Build.VERSION.SDK_INT == 26, "test must run on Android 8.0 API 26");
            ClassLoader loader = target.getClassLoader();
            Class<?> core = Class.forName("com.hqzl.car.RustAppCore", true, loader);
            Class<?> manifest = Class.forName("com.hqzl.car.RustThemeManifest", true, loader);
            demand(core.getClassLoader() == loader && manifest.getClassLoader() == loader,
                    "test must invoke the installed production bridge");

            String version = (String) nativeCall(core, "updateVersionTag", new Class<?>[]{String.class}, " V1.2.3 ");
            demand("V1.2.3".equals(version), "updateVersionTag JNI contract");
            int restore = (Integer) nativeCall(core, "themeRestore", new Class<?>[]{String.class}, "v162_old");
            demand(restore == 3, "themeRestore JNI contract");
            int[] palette = (int[]) nativeCall(core, "themePalette",
                    new Class<?>[]{long.class, int.class, boolean.class}, 0L, 2, true);
            demand(palette != null && palette.length == 14 && palette[0] == 0 && palette[12] == 0,
                    "palette capability gate must return zeros without a session");

            int[] demo = (int[]) nativeCall(core, "serviceDisplay", new Class<?>[]{boolean.class}, true);
            int[] missing = (int[]) nativeCall(core, "serviceDisplay", new Class<?>[]{boolean.class}, false);
            demand(demo != null && demo.length == 24 && demo[1] == 4300 && demo[17] == 0, "service demo");
            demand(Arrays.equals(missing, new int[]{1,-1,-1,-1,-1,-1,0,0,0,0,0,0}), "service missing");
            double[] overview = (double[]) nativeCall(core, "drivingOverview",
                    new Class<?>[]{boolean.class, double.class, double.class, double.class,
                      double.class, double.class, double.class}, false, 12000.0, 0.0, 5.0, 99.5, 6.25, 32.0);
            demand(overview != null && overview.length == 10 && overview[0] == 12000.0 &&
                    Double.isNaN(overview[7]) && Double.isNaN(overview[8]) && overview[9] == 1.0,
                    "driving overview JNI contract");
            Class<?>[] updateTypes = {int.class, int.class, int.class, int.class, int.class, int.class};
            String[] telemetry = (String[]) nativeCall(core, "telemetryTimeDisplay",
                    updateTypes, 3, 2024, 2, 29, 0, 7);
            demand(Arrays.equals(telemetry, new String[]{
                    "车辆数据更新于 2024/02/29 00:07", "02-29 更新", "2024/02/29 00:07"}),
                    "telemetry timestamp JNI contract");
            String[] syncing = (String[]) nativeCall(core, "telemetryTimeDisplay",
                    updateTypes, 1, 0, 0, 0, 0, 0);
            demand(Arrays.equals(syncing, new String[]{"正在同步车辆数据…", "同步中", ""}),
                    "missing telemetry timestamp while syncing");
            Class<?>[] tripDateTypes = {int.class, int.class, int.class};
            demand("02-29".equals(nativeCall(core, "telemetryTripDate", tripDateTypes, 2000, 2, 29)),
                    "trip date JNI contract");
            demand(nativeCall(core, "telemetryTripDate", tripDateTypes, 1900, 2, 29) == null,
                    "invalid trip date must not be formatted");
            byte[] source = "{\"themes\":[{\"id\":\"qa_guest\",\"name\":\"主题🚗\"}]}"
                    .getBytes(StandardCharsets.UTF_8);
            byte[] decoded = (byte[]) nativeCall(manifest, "normalize", new Class<?>[]{byte[].class}, source);
            demand(decoded != null && new String(decoded, StandardCharsets.UTF_8).contains("主题🚗"),
                    "theme manifest JNI UTF-8 contract");
            result.putString("hq_rust_result", "PASS_API26_RELEASE_DIRECT_JNI");
            result.putString("api", String.valueOf(Build.VERSION.SDK_INT));
            result.putString("native_library_dir", app.nativeLibraryDir);
            result.putString("process_64_bit", String.valueOf(android.os.Process.is64Bit()));
            result.putString("stream", "\nPASS API 26 Release direct JNI: theme, version, palette, service, driving, telemetry, catalog\n");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("stream", "\nFAIL direct JNI: " + failure.getClass().getName() + ": "
                    + failure.getMessage() + "\n");
            finish(Activity.RESULT_CANCELED, result);
        }
    }
}
