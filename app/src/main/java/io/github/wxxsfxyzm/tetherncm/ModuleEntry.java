package io.github.wxxsfxyzm.tetherncm;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.error.HookFailedError;

public final class ModuleEntry extends XposedModule {
    private static final String TAG = "TetherNcm";
    private static final String SCREEN = "com.android.settings.MiuiTetherSettings";
    private static final int WAIT_MS = 10_000;
    private final UsbRequest request = new UsbRequest();
    private WeakReference<Object> current = new WeakReference<>(null);
    private Method context, enabled, refresh, attached;
    private Field preference, regexes;

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!"com.android.settings".equals(param.getPackageName())) return;
        try {
            install(param.getClassLoader());
        } catch (ReflectiveOperationException | RuntimeException e) {
            log(Log.ERROR, TAG, "Cannot install Settings hooks: " + e);
        }
    }

    private boolean ncm(Object screen) {
        try {
            Context ctx = (Context) context.invoke(screen);
            return ctx != null && Settings.Global.getInt(ctx.getContentResolver(),
                    ProtocolPicker.SETTING, -1) == 1;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private void install(ClassLoader loader) throws ReflectiveOperationException {
        Class<?> screen = loader.loadClass(SCREEN);
        context = screen.getMethod("getContext");
        attached = screen.getMethod("isAdded");
        refresh = screen.getDeclaredMethod("updateState");
        refresh.setAccessible(true);
        preference = screen.getDeclaredField("mUsbTether");
        preference.setAccessible(true);
        enabled = preference.getType().getMethod("setEnabled", boolean.class);
        regexes = screen.getDeclaredField("mUsbRegexs");
        regexes.setAccessible(true);
        Method update = screen.getDeclaredMethod("updateUsbState",
                String[].class, String[].class, String[].class);
        Method toggle = screen.getDeclaredMethod("setUsbTethering", boolean.class);
        ProtocolPicker picker = new ProtocolPicker(loader, request);
        Handler ui = new Handler(Looper.getMainLooper());

        hook(update).intercept(chain -> {
            Object owner = chain.getThisObject();
            if (!ncm(owner)) {
                Object result = chain.proceed();
                picker.refreshLock(preference.get(owner));
                return result;
            }
            String[] active = (String[]) chain.getArg(1);
            String[] errors = (String[]) chain.getArg(2);
            String[] original = (String[]) regexes.get(owner);
            // Limit the extra match to this invocation, even if Settings throws.
            regexes.set(owner, UsbRequest.includeNcm(original));
            try {
                Object result = chain.proceed();
                if (UsbRequest.hasNcm(active) || UsbRequest.hasNcm(errors)) {
                    if (request.finish()) log(Log.INFO, TAG,
                            UsbRequest.hasNcm(active) ? "NCM tethered" : "NCM interface error");
                } else if (request.pending()) {
                    current = new WeakReference<>(owner);
                    Object usb = preference.get(owner);
                    if (usb != null) enabled.invoke(usb, false);
                }
                picker.refreshLock(preference.get(owner));
                return result;
            } finally {
                regexes.set(owner, original);
            }
        });

        hook(toggle).intercept(chain -> {
            Object owner = chain.getThisObject();
            if (!Boolean.TRUE.equals(chain.getArg(0)) || !ncm(owner)) {
                request.finish();
                return chain.proceed();
            }
            int ticket = request.begin();
            if (ticket == 0) {
                log(Log.INFO, TAG, "Ignored duplicate USB start");
                return null;
            }
            current = new WeakReference<>(owner);
            ui.postDelayed(() -> {
                if (request.expire(ticket)) {
                    log(Log.WARN, TAG, "USB still pending after 10s, refreshing Settings");
                    refreshIfAttached(current.get());
                }
            }, WAIT_MS);
            picker.refreshLock(preference.get(owner));
            log(Log.INFO, TAG, "Waiting for NCM");
            try {
                return chain.proceed();
            } catch (Throwable t) {
                request.expire(ticket);
                picker.refreshLock(preference.get(owner));
                throw t;
            }
        });
        hook(screen.getDeclaredMethod("onStart")).intercept(chain -> {
            Object result = chain.proceed();
            try {
                picker.attach(preference.get(chain.getThisObject()));
            } catch (ReflectiveOperationException | RuntimeException e) {
                Log.e(TAG, "Cannot add USB protocol row", e);
            }
            return result;
        });
        installOptionalFailureHook(loader, toggle, ui);
        log(Log.INFO, TAG, "MiuiTetherSettings hooks installed");
    }

    private void installOptionalFailureHook(ClassLoader loader, Method toggle, Handler ui) {
        try {
            Class<?> callback = loader.loadClass(SCREEN + "$14");
            Method enclosing = callback.getEnclosingMethod();
            if (enclosing != null && !toggle.equals(enclosing)) return;
            Method failed = callback.getDeclaredMethod("onTetheringFailed");
            if (failed.getReturnType() != void.class) return;
            hook(failed).intercept(chain -> {
                if (request.finish()) {
                    log(Log.WARN, TAG, "USB start failed, keeping stock cleanup");
                    ui.postDelayed(() -> {
                        if (!request.pending()) refreshIfAttached(current.get());
                    }, 1000);
                }
                return chain.proceed();
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError | HookFailedError ignored) {
            // Anonymous callback numbers vary by ROM. USB state updates and timeout still apply.
        }
    }

    private void refreshIfAttached(Object owner) {
        try {
            if (owner != null && Boolean.TRUE.equals(attached.invoke(owner))) refresh.invoke(owner);
        } catch (ReflectiveOperationException | RuntimeException e) {
            log(Log.WARN, TAG, "Settings refresh failed: " + e);
        }
    }
}
