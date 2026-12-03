package com.fuck.android.rimet.modern;

import android.content.SharedPreferences;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedInterface.Hooker;

/** libxposed API 102 entry point. Scope: com.tencent.wework (企业微信). */
public final class ModernModule extends XposedModule {
    private static final String TARGET = "com.tencent.wework";

    private final Set<Method> installed = new HashSet<>();
    private SharedPreferences preferences;
    private String process;

    @Override
    public void onModuleLoaded(ModuleLoadedParam param) {
        process = param.getProcessName();
        ModuleLog.sink = (level, message, error) -> log(level, "WeWorkLoc", message, error);
        ModuleLog.info("API 102 module loaded: " + process);
        SnapshotStore.attach(this);
        try {
            preferences = getRemotePreferences(ProfileStorage.GROUP);
        } catch (RuntimeException error) {
            ModuleLog.error("Remote preferences not ready", error);
        }
    }

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!TARGET.equals(param.getPackageName())) return;
        ClassLoader loader = param.getClassLoader();
        ModuleLog.info("LoadPackage: pkg=" + param.getPackageName() + " proc=" + process);
        try {
            SnapshotStore.attach(this);
            LocationHooks.install(this, loader);
            FrameworkHooks.install(this, loader);
            WeComHooks.install(this, loader);
            StealthHooks.install(this, loader);
            ModuleLog.info("WeCom hooks ready");
        } catch (Throwable error) {
            ModuleLog.error("Hook installation failed", error);
        }
    }

    String snapshotPayload() {
        SharedPreferences current = preferences;
        try {
            if (current == null) {
                current = getRemotePreferences(ProfileStorage.GROUP);
                preferences = current;
            }
            return SnapshotStore.readString(current, ProfileStorage.PAYLOAD);
        } catch (Throwable error) {
            preferences = null;
            return null;
        }
    }

    synchronized void install(Class<?> owner, String name, Class<?>[] args, Hooker hooker) {
        if (owner == null) return;
        try {
            install(owner.getMethod(name, args), hooker);
        } catch (Throwable error) {
            ModuleLog.error("Hook unavailable: " + owner.getName() + "#" + name, error);
        }
    }

    synchronized void installOptional(Class<?> owner, String name, Class<?>[] args, Hooker hooker) {
        if (owner == null) return;
        try {
            Method method = owner.getMethod(name, args);
            if (Modifier.isAbstract(method.getModifiers())) {
                ModuleLog.info("Skip abstract hook: " + owner.getName() + "#" + name);
                return;
            }
            install(method, hooker);
        } catch (Throwable error) {
            ModuleLog.info("Skip optional hook: " + owner.getName() + "#" + name);
        }
    }

    synchronized void install(Method method, Hooker hooker) {
        if (method == null || installed.contains(method)) return;
        try {
            hook(method).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(hooker);
            installed.add(method);
            ModuleLog.info("Hook installed: " + method.getDeclaringClass().getName() + "#" + method.getName());
        } catch (Throwable error) {
            ModuleLog.error("Hook failed: " + method.getDeclaringClass().getName() + "#" + method.getName(), error);
        }
    }
}