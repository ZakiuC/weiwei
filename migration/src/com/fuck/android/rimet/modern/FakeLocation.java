package com.fuck.android.rimet.modern;

import android.location.Location;
import android.os.Bundle;
import android.os.SystemClock;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Random;

/**
 * Builds the location objects expected by the Tencent location SDK and the framework.
 *
 * <p>Every fix is the saved snapshot point plus a small random offset (within a few metres,
 * capped by the snapshot accuracy). Real GPS never reports the exact same double twice, and a
 * month of bit-identical coordinates is itself an obvious fake-location signal. The offset is
 * derived from a 2-second time bucket so the Tencent SDK, framework listeners and WeCom's own
 * converters all see the same point for one fix, then a new point for the next fix.</p>
 */
public final class FakeLocation {
    private static final String GPS = "gps";
    private static final long JITTER_PERIOD_MS = 2000L;
    /** Offsets stay inside the reported accuracy circle so the fix still looks like a real GPS fix. */
    private static final double MAX_JITTER_METERS = 12.0;
    private static final double JITTER_ACCURACY_RATIO = 0.5;
    private static final double EARTH_RADIUS_METERS = 6371000.0;

    private FakeLocation() {
    }

    /** One coherent fix shared by all layers for the current 2-second time bucket. */
    public static final class Fix {
        public final double latitude;
        public final double longitude;
        public final float accuracy;

        Fix(double latitude, double longitude, float accuracy) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.accuracy = accuracy;
        }
    }

    public static Fix currentFix(SnapshotData snapshot) {
        return computeFix(snapshot, System.currentTimeMillis() / JITTER_PERIOD_MS);
    }

    static Fix computeFix(SnapshotData snapshot, long epoch) {
        float baseAccuracy = snapshot.accuracy > 0.0f ? snapshot.accuracy : 30.0f;
        long seed = epoch * 0x9E3779B97F4A7C15L
                ^ Double.doubleToLongBits(snapshot.latitude)
                ^ (Double.doubleToLongBits(snapshot.longitude) * 31L);
        Random random = new Random(seed);

        double radius = Math.min(MAX_JITTER_METERS, baseAccuracy * JITTER_ACCURACY_RATIO);
        double angle = random.nextDouble() * Math.PI * 2.0;
        double distance = Math.sqrt(random.nextDouble()) * radius;
        double latitude = snapshot.latitude
                + Math.toDegrees(distance * Math.cos(angle) / EARTH_RADIUS_METERS);
        double cosLatitude = Math.max(1e-6, Math.cos(Math.toRadians(snapshot.latitude)));
        double longitude = snapshot.longitude
                + Math.toDegrees(distance * Math.sin(angle) / (EARTH_RADIUS_METERS * cosLatitude));
        latitude = Math.max(-90.0, Math.min(90.0, latitude));
        longitude = ((longitude + 540.0) % 360.0) - 180.0;
        // Accuracy moves within the snapshot's own quality; never worse than the saved value.
        float accuracy = (float) (baseAccuracy * (0.9 + 0.1 * random.nextDouble()));
        return new Fix(latitude, longitude, accuracy);
    }

    public static Object tencent(Class<?> type, SnapshotData snapshot) {
        if (type == null || snapshot == null) return null;
        try {
            return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                    new TencentHandler(snapshot));
        } catch (Throwable error) {
            ModuleLog.error("Cannot create TencentLocation", error);
            return null;
        }
    }

    public static Location framework(String provider, SnapshotData snapshot) {
        if (snapshot == null) return null;
        Fix fix = currentFix(snapshot);
        Location location = new Location(provider == null || provider.length() == 0 ? GPS : provider);
        location.setLatitude(fix.latitude);
        location.setLongitude(fix.longitude);
        location.setAltitude(snapshot.altitude);
        location.setAccuracy(fix.accuracy);
        location.setSpeed(Math.max(0.0f, snapshot.speed));
        location.setBearing(snapshot.bearing);
        long now = System.currentTimeMillis();
        location.setTime(now);
        try {
            Location.class.getMethod("setElapsedRealtimeNanos", long.class)
                    .invoke(location, SystemClock.elapsedRealtimeNanos());
        } catch (Throwable ignored) {
            // Android 4.1 does not expose elapsed realtime on Location.
        }
        Bundle extras = new Bundle();
        extras.putLong("elapsedRealtimeNanos", SystemClock.elapsedRealtimeNanos());
        extras.putString("source", "gps");
        location.setExtras(extras);
        return location;
    }

    private static final class TencentHandler implements InvocationHandler {
        private final SnapshotData snapshot;
        private final Fix fix;

        TencentHandler(SnapshotData snapshot) {
            this.snapshot = snapshot;
            this.fix = currentFix(snapshot);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            String name = method.getName();
            if ("toString".equals(name)) return "TencentLocation";
            if ("hashCode".equals(name)) return System.identityHashCode(proxy);
            if ("equals".equals(name)) return proxy == (args == null || args.length == 0 ? null : args[0]);

            if ("getLatitude".equals(name)) return fix.latitude;
            if ("getLongitude".equals(name)) return fix.longitude;
            if ("getAltitude".equals(name)) return snapshot.altitude;
            if ("getAccuracy".equals(name)) return fix.accuracy;
            if ("getSpeed".equals(name)) return snapshot.speed;
            if ("getBearing".equals(name)) return snapshot.bearing;
            if ("getDirection".equals(name)) return (double) snapshot.bearing;
            if ("getTime".equals(name)) return System.currentTimeMillis();
            if ("getElapsedRealtime".equals(name)) return SystemClock.elapsedRealtime();

            if ("getProvider".equals(name)) return GPS;
            if ("getName".equals(name)) return snapshot.displayName();
            if ("getAddress".equals(name)) return snapshot.displayAddress();
            if ("getProvince".equals(name)) return snapshot.province;
            if ("getCity".equals(name)) return snapshot.city;
            if ("getDistrict".equals(name)) return snapshot.district;
            if ("getTown".equals(name)) return snapshot.district;
            if ("getVillage".equals(name)) return "";
            if ("getStreet".equals(name)) return snapshot.street;
            if ("getStreetNo".equals(name)) return snapshot.streetNo;
            if ("getCityCode".equals(name)) return snapshot.cityCode;
            if ("getNation".equals(name)) return snapshot.country;
            if ("getIndoorBuildingId".equals(name)) return snapshot.buildingId;
            if ("getIndoorBuildingFloor".equals(name)) return snapshot.floor;
            if ("getIndoorLocationType".equals(name)) return 0;
            if ("getCoordinateType".equals(name)) return 1;
            if ("getPoiList".equals(name)) return Collections.emptyList();
            if ("getExtra".equals(name)) return new Bundle();
            if ("getAreaStat".equals(name)) return null;

            // Tencent's own anti-cheat fields must look like an ordinary GPS fix.
            if ("getFakeProbability".equals(name)) return 0.0f;
            if ("getFakeReason".equals(name)) return 0;
            if ("isMockGps".equals(name)) return 0;
            if ("getGpsQuality".equals(name)) return 1;
            if ("getGPSRssi".equals(name)) return 0;

            Class<?> type = method.getReturnType();
            if (type == boolean.class) return false;
            if (type == int.class) return 0;
            if (type == long.class) return 0L;
            if (type == float.class) return 0.0f;
            if (type == double.class) return 0.0d;
            return null;
        }
    }
}
