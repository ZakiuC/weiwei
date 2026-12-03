package com.fuck.android.rimet.modern;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Framework-level hooks so WeCom reads the recorded Wi-Fi / cell scene instead of the live one. */
public final class FrameworkHooks {
    private FrameworkHooks() {
    }

    public static void install(ModernModule module, ClassLoader loader) {
        hookWifi(module, loader);
        hookTelephony(module, loader);
        hookMockLocationFlags(module, loader);
    }

    private static void hookWifi(ModernModule module, ClassLoader loader) {
        Class<?> wifi = LocationHooks.find("android.net.wifi.WifiManager", loader);
        if (wifi != null) {
            module.install(wifi, "getConnectionInfo", new Class<?>[0], chain -> {
                SnapshotData snapshot = SnapshotStore.current();
                if (snapshot == null || snapshot.wifiInfo == null) return chain.proceed();
                Class<?> expected = ((Method) chain.getExecutable()).getReturnType();
                return expected.isInstance(snapshot.wifiInfo) ? snapshot.wifiInfo : chain.proceed();
            });
            module.install(wifi, "getScanResults", new Class<?>[0], chain -> {
                SnapshotData snapshot = SnapshotStore.current();
                if (snapshot == null || snapshot.scanResults == null) return chain.proceed();
                return new ArrayList<Object>(snapshot.scanResults);
            });
            module.install(wifi, "isWifiEnabled", new Class<?>[0], chain -> {
                SnapshotData snapshot = SnapshotStore.current();
                return snapshot != null ? snapshot.wifiEnabled : chain.proceed();
            });
        }
    }

    private static void hookTelephony(ModernModule module, ClassLoader loader) {
        Class<?> telephony = LocationHooks.find("android.telephony.TelephonyManager", loader);
        if (telephony == null) return;
        module.install(telephony, "getAllCellInfo", new Class<?>[0], chain -> {
            SnapshotData snapshot = SnapshotStore.current();
            if (snapshot == null || snapshot.cellInfoList == null) return chain.proceed();
            return new ArrayList<Object>(snapshot.cellInfoList);
        });
    }

    /** Keep "mock location" answers clean for WeCom, the Tencent SDK and any risk-control SDK. */
    private static void hookMockLocationFlags(ModernModule module, ClassLoader loader) {
        Class<?> manager = LocationHooks.find("android.location.LocationManager", loader);
        if (manager != null) {
            module.install(manager, "isProviderEnabled", new Class<?>[]{String.class}, chain -> true);
            module.install(manager, "isLocationEnabled", new Class<?>[0], chain -> true);
        }
        Class<?> location = LocationHooks.find("android.location.Location", loader);
        if (location != null) {
            module.install(location, "isFromMockProvider", new Class<?>[0], chain -> false);
            module.install(location, "isMock", new Class<?>[0], chain -> false);
        }

        for (String owner : new String[]{"android.provider.Settings$Secure",
                "android.provider.Settings$Global"}) {
            Class<?> settings = LocationHooks.find(owner, loader);
            if (settings == null) continue;
            module.install(settings, "getString",
                    new Class<?>[]{android.content.ContentResolver.class, String.class}, chain -> {
                        Object name = chain.getArg(1);
                        if ("mock_location".equals(name)) return "0";
                        return chain.proceed();
                    });
            module.install(settings, "getInt",
                    new Class<?>[]{android.content.ContentResolver.class, String.class}, chain -> {
                        Object name = chain.getArg(1);
                        if ("mock_location".equals(name)) return 0;
                        return chain.proceed();
                    });
            module.install(settings, "getInt",
                    new Class<?>[]{android.content.ContentResolver.class, String.class, int.class}, chain -> {
                        Object name = chain.getArg(1);
                        if ("mock_location".equals(name)) return 0;
                        return chain.proceed();
                    });
        }

        Class<?> appOps = LocationHooks.find("android.app.AppOpsManager", loader);
        if (appOps == null) return;
        int mockOp = 66; // AppOpsManager.OP_MOCK_LOCATION
        for (String name : new String[]{"checkOp", "checkOpNoThrow", "noteOp", "noteOpNoThrow"}) {
            module.install(appOps, name, new Class<?>[]{String.class, int.class, String.class}, chain -> {
                if (isMockOp(chain.getArg(0), mockOp)) return 1; // MODE_ERRORED
                return chain.proceed();
            });
            module.install(appOps, name, new Class<?>[]{int.class, int.class, String.class}, chain -> {
                if (isMockOp(chain.getArg(0), mockOp)) return 1;
                return chain.proceed();
            });
            module.install(appOps, name, new Class<?>[]{int.class, String.class, String.class}, chain -> {
                if (isMockOp(chain.getArg(0), mockOp)) return 1;
                return chain.proceed();
            });
        }
        module.install(appOps, "getPackagesForOps", new Class<?>[]{int.class}, chain -> {
            Object op = chain.getArg(0);
            if (op instanceof Integer && (Integer) op == mockOp) return Collections.emptyList();
            return chain.proceed();
        });
        module.install(appOps, "getPackagesForOps", new Class<?>[]{String[].class}, chain -> {
            Object ops = chain.getArg(0);
            if (ops instanceof String[]) {
                for (String op : (String[]) ops) {
                    if ("android:mock_location".equals(op)) return Collections.emptyList();
                }
            }
            return chain.proceed();
        });
    }

    private static boolean isMockOp(Object op, int mockOp) {
        if (op instanceof Integer && (Integer) op == mockOp) return true;
        return op instanceof String && "android:mock_location".equals(op);
    }

    static List<Object> copy(List<?> source) {
        return source == null ? null : new ArrayList<Object>(source);
    }
}