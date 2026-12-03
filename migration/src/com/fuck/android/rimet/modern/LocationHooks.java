package com.fuck.android.rimet.modern;

import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import io.github.libxposed.api.XposedInterface.Chain;

/**
 * Location hooks. The Tencent SDK keeps running so status updates and error handling stay
 * untouched; every delivered fix is replaced, and a fallback fix is posted if the SDK does not
 * answer in time (indoors, no GPS, network-only devices).
 */
public final class LocationHooks {
    private static final String TENCT_MANAGER = "com.tencent.map.geolocation.sapp.TencentLocationManager";
    private static final String TENCT_REQUEST = "com.tencent.map.geolocation.sapp.TencentLocationRequest";
    private static final String TENCT_LISTENER = "com.tencent.map.geolocation.sapp.TencentLocationListener";
    private static final String TENCT_LOCATION = "com.tencent.map.geolocation.sapp.TencentLocation";
    private static final String FRAMEWORK_LOCATION = "android.location.Location";
    private static final String FRAMEWORK_LISTENER = "android.location.LocationListener";

    private static final Map<Object, Long> LAST_DELIVERY =
            Collections.synchronizedMap(new WeakHashMap<Object, Long>());
    private static final Map<String, Long> LOGGED = new HashMap<>();

    private LocationHooks() {
    }

    public static void install(ModernModule module, ClassLoader loader) {
        Class<?> tencentLocation = find(TENCT_LOCATION, loader);
        Class<?> tencentListener = find(TENCT_LISTENER, loader);
        Class<?> tencentManager = find(TENCT_MANAGER, loader);
        Class<?> tencentRequest = find(TENCT_REQUEST, loader);

        if (tencentLocation != null && tencentListener != null && tencentManager != null) {
            hookTencentManager(module, tencentManager, tencentRequest, tencentListener, tencentLocation);
        }
        hookWeComLocationConverters(module, loader, tencentLocation);
        hookWeComListener(module, loader, tencentLocation);
        hookFrameworkLocation(module, loader);
    }

    private static void hookTencentManager(ModernModule module, Class<?> manager,
                                           Class<?> request, Class<?> listener, Class<?> location) {
        module.install(manager, "getLastKnownLocation", new Class<?>[0], chain -> {
            SnapshotData snapshot = SnapshotStore.current();
            Object fake = FakeLocation.tencent(location, snapshot);
            return fake != null ? fake : chain.proceed();
        });
        hookRequest(module, manager, request, listener, location,
                "requestLocationUpdates", new Class<?>[]{request, listener});
        hookRequest(module, manager, request, listener, location,
                "requestLocationUpdates", new Class<?>[]{request, listener, Looper.class});
        hookRequest(module, manager, request, listener, location,
                "requestSingleFreshLocation", new Class<?>[]{request, listener, Looper.class});
        hookRequest(module, manager, request, listener, location,
                "requestSingleFreshLocation", new Class<?>[]{request, listener, Looper.class, boolean.class});
    }

    private static void hookRequest(ModernModule module, Class<?> manager, Class<?> request,
                                    Class<?> listenerType, Class<?> locationType,
                                    String name, Class<?>[] signature) {
        if (request != null && !signature[0].equals(request)) return;
        module.install(manager, name, signature, chain -> {
            Object listener = chain.getArg(1);
            if (listener != null && listenerType.isInstance(listener)) {
                Method callback = listenerMethod(listener.getClass(), locationType);
                if (callback != null) {
                    hookTencentCallback(module, callback, locationType);
                    Looper looper = null;
                    Object candidate = chain.getArgs().size() > 2 ? chain.getArg(2) : null;
                    if (candidate instanceof Looper) looper = (Looper) candidate;
                    scheduleTencent(listener, callback, looper, locationType);
                }
            }
            return chain.proceed();
        });
    }

    private static void hookTencentCallback(ModernModule module, Method callback, Class<?> locationType) {
        module.install(callback, chain -> {
            SnapshotData snapshot = SnapshotStore.current();
            if (snapshot == null) return chain.proceed();
            Object fake = FakeLocation.tencent(locationType, snapshot);
            if (fake == null) return chain.proceed();
            Object[] args = chain.getArgs().toArray();
            if (args.length > 0 && args[0] != null) {
                args[0] = fake;
                touch(chain.getThisObject());
                logDelivery("Tencent", chain.getThisObject());
            }
            return chain.proceed(args);
        });
    }

    /** u14 is the attendance location listener in WeCom 5.0.10; a direct hook is cheap insurance. */
    private static void hookWeComListener(ModernModule module, ClassLoader loader, Class<?> locationType) {
        if (locationType == null) return;
        Class<?> target = find("u14", loader);
        if (target == null) return;
        module.install(target, "onLocationChanged",
                new Class<?>[]{locationType, int.class, String.class}, chain -> {
                    SnapshotData snapshot = SnapshotStore.current();
                    if (snapshot == null) return chain.proceed();
                    Object fake = FakeLocation.tencent(locationType, snapshot);
                    if (fake == null) return chain.proceed();
                    Object[] args = chain.getArgs().toArray();
                    args[0] = fake;
                    touch(chain.getThisObject());
                    return chain.proceed(args);
                });
    }

    /** d5u converts TencentLocation to WeCom's j4u model; replace the argument at the source. */
    private static void hookWeComLocationConverters(ModernModule module, ClassLoader loader,
                                                    Class<?> locationType) {
        if (locationType == null) return;
        Class<?> converter = find("d5u", loader);
        if (converter == null) return;
        module.install(converter, "j", new Class<?>[]{locationType}, chain -> {
            Object[] args = replaceFirst(chain, locationType);
            return args == null ? chain.proceed() : chain.proceed(args);
        });
        module.install(converter, "k", new Class<?>[]{locationType, boolean.class}, chain -> {
            Object[] args = replaceFirst(chain, locationType);
            return args == null ? chain.proceed() : chain.proceed(args);
        });
    }

    private static void hookFrameworkLocation(ModernModule module, ClassLoader loader) {
        Class<?> locationClass = find(FRAMEWORK_LOCATION, loader);
        Class<?> listenerClass = find(FRAMEWORK_LISTENER, loader);
        if (locationClass == null || listenerClass == null) return;
        Class<?> manager = find("android.location.LocationManager", loader);
        if (manager == null) return;

        module.install(manager, "getLastKnownLocation", new Class<?>[]{String.class}, chain -> {
            SnapshotData snapshot = SnapshotStore.current();
            Object provider = chain.getArg(0);
            Location fake = FakeLocation.framework(provider instanceof String ? (String) provider : null, snapshot);
            return fake != null ? fake : chain.proceed();
        });

        hookFrameworkRequest(module, manager, listenerClass, locationClass,
                "requestLocationUpdates", new Class<?>[]{String.class, long.class, float.class, listenerClass});
        hookFrameworkRequest(module, manager, listenerClass, locationClass,
                "requestLocationUpdates", new Class<?>[]{String.class, long.class, float.class, listenerClass, Looper.class});
        hookFrameworkRequest(module, manager, listenerClass, locationClass,
                "requestSingleUpdate", new Class<?>[]{String.class, listenerClass, Looper.class});
        hookFrameworkRequest(module, manager, listenerClass, locationClass,
                "requestLocationUpdates", new Class<?>[]{long.class, float.class,
                        find("android.location.Criteria", loader), listenerClass, Looper.class});
    }

    private static void hookFrameworkRequest(ModernModule module, Class<?> manager,
                                             Class<?> listenerType, Class<?> locationType,
                                             String name, Class<?>[] signature) {
        for (Class<?> type : signature) {
            if (type == null) return;
        }
        module.install(manager, name, signature, chain -> {
            Object[] args = chain.getArgs().toArray();
            for (Object argument : args) {
                if (argument == null || !listenerType.isInstance(argument)) continue;
                Method callback = listenerMethod(argument.getClass(), locationType);
                if (callback == null) continue;
                hookFrameworkCallback(module, callback, locationType);
                Looper looper = null;
                for (Object candidate : args) {
                    if (candidate instanceof Looper) looper = (Looper) candidate;
                }
                scheduleFramework(argument, callback, looper, locationType);
            }
            return chain.proceed();
        });
    }

    private static void hookFrameworkCallback(ModernModule module, Method callback, Class<?> locationType) {
        module.install(callback, chain -> {
            SnapshotData snapshot = SnapshotStore.current();
            if (snapshot == null) return chain.proceed();
            Object[] args = chain.getArgs().toArray();
            if (args.length == 0) return chain.proceed();
            Object original = args[0];
            String provider = original instanceof Location ? ((Location) original).getProvider() : null;
            Location fake = FakeLocation.framework(provider, snapshot);
            if (fake == null) return chain.proceed();
            args[0] = fake;
            touch(chain.getThisObject());
            logDelivery("framework", chain.getThisObject());
            return chain.proceed(args);
        });
    }

    private static void scheduleTencent(Object listener, Method callback, Looper looper,
                                        Class<?> locationType) {
        Handler handler = new Handler(looper != null ? looper : Looper.getMainLooper());
        handler.postDelayed(() -> {
            if (recentlyDelivered(listener)) return;
            SnapshotData snapshot = SnapshotStore.current();
            Object fake = FakeLocation.tencent(locationType, snapshot);
            if (fake == null) return;
            try {
                callback.invoke(listener, fake, 0, "OK");
                touch(listener);
                logDelivery("Tencent(fallback)", listener);
            } catch (Throwable error) {
                ModuleLog.error("Cannot deliver fallback Tencent location", error);
            }
        }, 600L);
    }

    private static void scheduleFramework(Object listener, Method callback, Looper looper,
                                          Class<?> locationType) {
        Handler handler = new Handler(looper != null ? looper : Looper.getMainLooper());
        handler.postDelayed(() -> {
            if (recentlyDelivered(listener)) return;
            SnapshotData snapshot = SnapshotStore.current();
            Location fake = FakeLocation.framework("gps", snapshot);
            if (fake == null) return;
            try {
                callback.invoke(listener, fake);
                touch(listener);
                logDelivery("framework(fallback)", listener);
            } catch (Throwable error) {
                ModuleLog.error("Cannot deliver fallback framework location", error);
            }
        }, 600L);
    }

    private static Object[] replaceFirst(Chain chain, Class<?> locationType) {
        SnapshotData snapshot = SnapshotStore.current();
        if (snapshot == null) return null;
        Object fake = FakeLocation.tencent(locationType, snapshot);
        if (fake == null) return null;
        Object[] args = chain.getArgs().toArray();
        if (args.length == 0) return null;
        args[0] = fake;
        return args;
    }

    private static Method listenerMethod(Class<?> type, Class<?> valueType) {
        try {
            return type.getMethod("onLocationChanged", valueType);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void logDelivery(String kind, Object listener) {
        String name = listener == null ? "unknown" : listener.getClass().getName();
        long now = SystemClock.elapsedRealtime();
        synchronized (LOGGED) {
            Long last = LOGGED.get(kind + ":" + name);
            if (last != null && now - last < 5000L) return;
            LOGGED.put(kind + ":" + name, now);
        }
        ModuleLog.info("Fake " + kind + " location -> " + name);
    }

    private static void touch(Object listener) {
        if (listener != null) LAST_DELIVERY.put(listener, SystemClock.elapsedRealtime());
    }

    private static boolean recentlyDelivered(Object listener) {
        Long last = LAST_DELIVERY.get(listener);
        return last != null && SystemClock.elapsedRealtime() - last < 1500L;
    }

    static Class<?> find(String name, ClassLoader loader) {
        try {
            return Class.forName(name, false, loader);
        } catch (Throwable ignored) {
            return null;
        }
    }
}