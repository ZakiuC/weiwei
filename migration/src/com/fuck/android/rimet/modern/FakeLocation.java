package com.fuck.android.rimet.modern;

import android.location.Location;
import android.os.Bundle;
import android.os.SystemClock;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;

/** Builds the location objects expected by the Tencent location SDK and the framework. */
public final class FakeLocation {
    private static final String GPS = "gps";

    private FakeLocation() {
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
        Location location = new Location(provider == null || provider.length() == 0 ? GPS : provider);
        location.setLatitude(snapshot.latitude);
        location.setLongitude(snapshot.longitude);
        location.setAltitude(snapshot.altitude);
        float accuracy = snapshot.accuracy > 0.0f ? snapshot.accuracy : 30.0f;
        location.setAccuracy(accuracy);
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

        TencentHandler(SnapshotData snapshot) {
            this.snapshot = snapshot;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            String name = method.getName();
            if ("toString".equals(name)) return "TencentLocation";
            if ("hashCode".equals(name)) return System.identityHashCode(proxy);
            if ("equals".equals(name)) return proxy == (args == null || args.length == 0 ? null : args[0]);

            if ("getLatitude".equals(name)) return snapshot.latitude;
            if ("getLongitude".equals(name)) return snapshot.longitude;
            if ("getAltitude".equals(name)) return snapshot.altitude;
            if ("getAccuracy".equals(name)) return snapshot.accuracy > 0.0f ? snapshot.accuracy : 30.0f;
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