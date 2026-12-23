import com.fuck.android.rimet.modern.FakeLocation;
import com.fuck.android.rimet.modern.SnapshotData;
import com.tencent.map.geolocation.sapp.TencentLocation;
import java.util.ArrayList;
import java.util.Arrays;

/** Pure-JVM contract test for the snapshot model and the TencentLocation proxy. */
public final class FakeLocationTest {
    static int checks;

    static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    public static final class WifiInfo {
        public String getSSID() { return "\"Corp-5G\""; }
        public String getBSSID() { return "aa:bb:cc:dd:ee:ff"; }
        public String getMacAddress() { return "02:00:00:00:00:01"; }
    }

    public static final class Wifi {
        public WifiInfo getConnectionInfo() { return new WifiInfo(); }
        public java.util.List<?> getScanResults() { return Arrays.asList("ap1", "ap2"); }
        public boolean getWifiEnabled() { return true; }
    }

    public static final class Cell {
        public java.util.List<?> getCellInfoList() { return new ArrayList<String>(Arrays.asList("cell")); }
        public String getOperator() { return "46000"; }
    }

    public static final class Location {
        public double getLatitude() { return 31.230416; }
        public double getLongitude() { return 121.473701; }
        public double getAltitude() { return 12.5; }
        public float getAccuracy() { return 18.0f; }
        public float getSpeed() { return 1.2f; }
        public float getBearing() { return 90.0f; }
        public String getAddress() { return "上海市黄浦区人民大道200号"; }
        public String getPoiName() { return "人民广场"; }
        public String getProvince() { return "上海市"; }
        public String getCity() { return "上海市"; }
        public String getDistrict() { return "黄浦区"; }
        public String getStreet() { return "人民大道"; }
        public String getStreetNum() { return "200号"; }
        public String getCityCode() { return "021"; }
        public String getAdCode() { return "310101"; }
        public String getCountry() { return "中国"; }
        public String getBuildingId() { return "B1"; }
        public String getFloor() { return "3F"; }
    }

    public static final class Profile {
        public Location c() { return new Location(); }
        public Wifi d() { return new Wifi(); }
        public Cell a() { return new Cell(); }
    }

    static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * 6371000.0 * Math.asin(Math.sqrt(a));
    }

    public static void main(String[] args) {
        SnapshotData data = SnapshotData.from(new Profile());
        check(data != null, "snapshot decodes");
        check(Math.abs(data.latitude - 31.230416) < 1e-9, "latitude");
        check(Math.abs(data.longitude - 121.473701) < 1e-9, "longitude");
        check(data.displayName().equals("人民广场"), "poi name");
        check(data.displayAddress().contains("人民大道"), "address");
        check("aa:bb:cc:dd:ee:ff".equals(data.bssid), "bssid unquoted");
        check("Corp-5G".equals(data.ssid), "ssid unquoted");
        check("aa:bb:cc:dd:ee:ff".equals(data.routerMac()), "router mac");
        check(data.wifiEnabled, "wifi state");
        check(data.scanResults != null && data.scanResults.size() == 2, "scan results");

        Object fake = FakeLocation.tencent(TencentLocation.class, data);
        check(fake instanceof TencentLocation, "proxy type");
        TencentLocation location = (TencentLocation) fake;
        double jitterDistance = distanceMeters(31.230416, 121.473701,
                location.getLatitude(), location.getLongitude());
        check(jitterDistance <= 9.000001, "proxy jitter within accuracy circle: " + jitterDistance);
        check(jitterDistance > 0.0, "proxy jitter applied");
        check(location.getAccuracy() >= 18.0f * 0.9f - 0.001f
                && location.getAccuracy() <= 18.0f + 0.001f, "accuracy stays in snapshot range");
        check(location.getProvider().equals("gps"), "provider");
        check(location.getName().equals("人民广场"), "name");
        check(location.getAddress().contains("人民大道"), "address proxy");
        check(location.getFakeProbability() == 0.0f, "fake probability clean");
        check(location.getFakeReason() == 0, "fake reason clean");
        check(location.isMockGps() == 0, "mock gps clean");
        check(location.getTime() > 1_600_000_000_000L, "fresh timestamp");
        check(location.getPoiList().isEmpty(), "empty poi list");
        check(location.getCoordinateType() == 1, "gcj02 coordinate type");
        System.out.println("PASS: " + checks + " snapshot/proxy assertions");
    }
}
