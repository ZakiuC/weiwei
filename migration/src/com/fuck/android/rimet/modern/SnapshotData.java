package com.fuck.android.rimet.modern;

import java.util.List;

/**
 * Immutable view over the selected "锤锤" snapshot. All objects coming from the snapshot are
 * framework or module classes decoded inside the target process; only plain values and
 * pass-through references leave this class.
 */
public final class SnapshotData {
    public final double latitude;
    public final double longitude;
    public final double altitude;
    public final float accuracy;
    public final float speed;
    public final float bearing;
    public final String address;
    public final String poiName;
    public final String province;
    public final String city;
    public final String district;
    public final String street;
    public final String streetNo;
    public final String cityCode;
    public final String adCode;
    public final String country;
    public final String buildingId;
    public final String floor;

    public final Object wifiInfo;
    public final List<?> scanResults;
    public final boolean wifiEnabled;
    public final String ssid;
    public final String bssid;
    public final String macAddress;

    public final List<?> cellInfoList;
    public final String operator;

    private SnapshotData(Object profile) {
        Object location = get(profile, "c");
        Object wifi = get(profile, "d");
        Object cell = get(profile, "a");

        latitude = dbl(location, "getLatitude", 0.0);
        longitude = dbl(location, "getLongitude", 0.0);
        altitude = dbl(location, "getAltitude", 0.0);
        accuracy = flt(location, "getAccuracy", 30.0f);
        speed = flt(location, "getSpeed", 0.0f);
        bearing = flt(location, "getBearing", 0.0f);
        address = str(location, "getAddress");
        poiName = str(location, "getPoiName");
        province = str(location, "getProvince");
        city = str(location, "getCity");
        district = str(location, "getDistrict");
        street = str(location, "getStreet");
        streetNo = str(location, "getStreetNum");
        cityCode = str(location, "getCityCode");
        adCode = str(location, "getAdCode");
        country = str(location, "getCountry");
        buildingId = str(location, "getBuildingId");
        floor = str(location, "getFloor");

        wifiInfo = get(wifi, "getConnectionInfo");
        Object scans = get(wifi, "getScanResults");
        scanResults = scans instanceof List ? (List<?>) scans : null;
        wifiEnabled = bool(wifi, "getWifiEnabled");
        ssid = clean(str(wifiInfo, "getSSID"));
        bssid = clean(str(wifiInfo, "getBSSID"));
        macAddress = clean(str(wifiInfo, "getMacAddress"));

        Object cells = get(cell, "getCellInfoList");
        cellInfoList = cells instanceof List ? (List<?>) cells : null;
        operator = str(cell, "getOperator");
    }

    public static SnapshotData from(Object profile) {
        if (profile == null) return null;
        try {
            SnapshotData data = new SnapshotData(profile);
            if (!data.isValid()) return null;
            return data;
        } catch (Throwable error) {
            ModuleLog.error("Cannot decode snapshot", error);
            return null;
        }
    }

    public boolean isValid() {
        return latitude >= -90.0 && latitude <= 90.0 && longitude >= -180.0 && longitude <= 180.0
                && !(latitude == 0.0 && longitude == 0.0);
    }

    public String displayName() {
        if (notEmpty(poiName)) return poiName;
        if (notEmpty(street)) return notEmpty(streetNo) ? street + streetNo : street;
        if (notEmpty(address)) return address;
        return "当前位置";
    }

    public String displayAddress() {
        if (notEmpty(address)) return address;
        StringBuilder builder = new StringBuilder();
        for (String part : new String[]{province, city, district, street, streetNo}) {
            if (notEmpty(part)) builder.append(part);
        }
        return builder.length() == 0 ? displayName() : builder.toString();
    }

    /** Gateway MAC reported by WeCom is the router MAC; in a home/office AP it equals the BSSID. */
    public String routerMac() {
        if (notEmpty(bssid)) return bssid;
        if (notEmpty(macAddress)) return macAddress;
        return "";
    }

    private static String clean(String value) {
        if (value == null) return "";
        String trimmed = value.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        }
        return "<unknown ssid>".equals(trimmed) ? "" : trimmed;
    }

    private static boolean notEmpty(String value) {
        return value != null && value.length() > 0 && !"null".equals(value);
    }

    private static Object get(Object receiver, String method) {
        if (receiver == null) return null;
        try {
            return receiver.getClass().getMethod(method).invoke(receiver);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String str(Object receiver, String method) {
        Object value = get(receiver, method);
        return value instanceof String ? (String) value : "";
    }

    private static double dbl(Object receiver, String method, double fallback) {
        Object value = get(receiver, method);
        return value instanceof Number ? ((Number) value).doubleValue() : fallback;
    }

    private static float flt(Object receiver, String method, float fallback) {
        Object value = get(receiver, method);
        return value instanceof Number ? ((Number) value).floatValue() : fallback;
    }

    private static boolean bool(Object receiver, String method) {
        Object value = get(receiver, method);
        return value instanceof Boolean && (Boolean) value;
    }
}