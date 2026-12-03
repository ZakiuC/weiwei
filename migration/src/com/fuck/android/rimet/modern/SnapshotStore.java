package com.fuck.android.rimet.modern;

import android.content.SharedPreferences;
import java.util.Map;

/** Reads the framework copy of the selected snapshot and caches the decoded result. */
public final class SnapshotStore {
    private static volatile ModernModule module;
    private static volatile String cachedPayload;
    private static volatile SnapshotData cached;

    private SnapshotStore() {
    }

    static void attach(ModernModule owner) {
        module = owner;
    }

    public static SnapshotData current() {
        ModernModule owner = module;
        if (owner == null) return null;
        String payload;
        try {
            payload = owner.snapshotPayload();
        } catch (Throwable error) {
            return null;
        }
        if (payload == null || payload.length() == 0) {
            cachedPayload = null;
            cached = null;
            return null;
        }
        SnapshotData hit = cached;
        if (hit != null && payload.equals(cachedPayload)) return hit;
        synchronized (SnapshotStore.class) {
            if (payload.equals(cachedPayload)) return cached;
            try {
                Object profile = ProfileStorage.decode(payload);
                SnapshotData decoded = SnapshotData.from(profile);
                cached = decoded;
                cachedPayload = payload;
                if (decoded != null) {
                    ModuleLog.info("Snapshot active: " + decoded.latitude + "," + decoded.longitude
                            + " acc=" + decoded.accuracy + " wifi=" + decoded.ssid + "/" + decoded.bssid);
                } else {
                    ModuleLog.info("Snapshot decoded to null");
                }
                return decoded;
            } catch (Throwable error) {
                ModuleLog.error("Cannot decode selected snapshot", error);
                cached = null;
                cachedPayload = null;
                return null;
            }
        }
    }

    static String readString(SharedPreferences preferences, String key) {
        if (preferences == null) return null;
        try {
            Map<String, ?> all = preferences.getAll();
            Object value = all.get(key);
            return value instanceof String ? (String) value : null;
        } catch (Throwable error) {
            return null;
        }
    }
}