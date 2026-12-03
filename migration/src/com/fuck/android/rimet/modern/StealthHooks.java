package com.fuck.android.rimet.modern;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Small privacy/stability touches that keep the module out of WeCom's package scans. */
public final class StealthHooks {
    private static final String SELF = "com.fuck.android.rimet";

    private StealthHooks() {
    }

    public static void install(ModernModule module, ClassLoader loader) {
        hideOwnPackage(module, loader);
    }

    private static void hideOwnPackage(ModernModule module, ClassLoader loader) {
        Class<?> pm = LocationHooks.find("android.app.ApplicationPackageManager", loader);
        if (pm == null) {
            ModuleLog.info("Package list hiding unavailable on this ROM");
            return;
        }
        module.installOptional(pm, "getInstalledPackages", new Class<?>[]{int.class}, chain -> filter(chain));
        module.installOptional(pm, "getInstalledApplications", new Class<?>[]{int.class}, chain -> filter(chain));
    }

    private static Object filter(io.github.libxposed.api.XposedInterface.Chain chain) throws Throwable {
        Object result = chain.proceed();
        if (!(result instanceof List)) return result;
        List<?> original = (List<?>) result;
        List<Object> filtered = new ArrayList<Object>(original.size());
        for (Object item : original) {
            if (!SELF.equals(packageName(item))) filtered.add(item);
        }
        return filtered;
    }

    private static String packageName(Object item) {
        if (item == null) return null;
        try {
            Field field = item.getClass().getField("packageName");
            Object value = field.get(item);
            return value instanceof String ? (String) value : null;
        } catch (Throwable error) {
            return null;
        }
    }
}