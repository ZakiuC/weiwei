package com.fuck.android.rimet.modern;

/**
 * WeCom 5.0.10.79131 specific points: the Wi-Fi helper ({@code ruz}) and the attendance
 * gateway-MAC helper ({@code i.I()}). Obfuscated names change between WeCom builds, so the code
 * is guarded by the exact installed version; the generic framework hooks still work otherwise.
 */
public final class WeComHooks {
    private WeComHooks() {
    }

    public static void install(ModernModule module, ClassLoader loader) {
        Class<?> wifi = LocationHooks.find("ruz", loader);
        if (wifi != null) {
            module.install(wifi, "D", new Class<?>[0], chain -> {
                SnapshotData snapshot = SnapshotStore.current();
                if (snapshot == null || snapshot.wifiInfo == null) return chain.proceed();
                return snapshot.wifiEnabled;
            });
            module.install(wifi, "p", new Class<?>[0], chain -> {
                SnapshotData snapshot = SnapshotStore.current();
                if (snapshot == null || snapshot.ssid.length() == 0) return chain.proceed();
                return snapshot.ssid;
            });
            module.install(wifi, "c", new Class<?>[0], chain -> {
                SnapshotData snapshot = SnapshotStore.current();
                if (snapshot == null || snapshot.bssid.length() == 0) return chain.proceed();
                return snapshot.bssid;
            });
            module.install(wifi, "f", new Class<?>[0], chain -> {
                SnapshotData snapshot = SnapshotStore.current();
                if (snapshot == null || snapshot.routerMac().length() == 0) return chain.proceed();
                return snapshot.routerMac();
            });
        }
        Class<?> attendance = LocationHooks.find(
                "com.tencent.wework.enterprise.attendance.controller.i", loader);
        if (attendance != null) {
            module.install(attendance, "I", new Class<?>[0], chain -> {
                SnapshotData snapshot = SnapshotStore.current();
                if (snapshot == null || snapshot.routerMac().length() == 0) return chain.proceed();
                return snapshot.routerMac();
            });
        }
    }
}