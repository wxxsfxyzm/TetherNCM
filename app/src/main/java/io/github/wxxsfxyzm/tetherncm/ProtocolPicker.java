package io.github.wxxsfxyzm.tetherncm;

import android.annotation.SuppressLint;
import android.content.Context;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import java.lang.reflect.Proxy;

final class ProtocolPicker {
    static final String SETTING = "tether_force_usb_functions";
    private static final String KEY = "tetherncm_usb_protocol";
    private static final String LOCKED = "停用网络共享以进行修改";
    private static final String TITLE = "USB 网络共享协议";
    private static final String[] NAMES = {"RNDIS", "NCM"};
    private final Class<?> pref, group, listener, dropdown;
    private final UsbRequest request;

    @SuppressLint("PrivateApi")
    ProtocolPicker(ClassLoader loader, UsbRequest request) throws ClassNotFoundException {
        this.request = request;
        pref = loader.loadClass("androidx.preference.Preference");
        dropdown = loader.loadClass("com.android.settingslib.miuisettings.preference.miuix.DropDownPreference");
        group = loader.loadClass("androidx.preference.PreferenceGroup");
        listener = loader.loadClass("androidx.preference.Preference$OnPreferenceChangeListener");
    }

    void attach(Object usb) throws ReflectiveOperationException {
        if (usb == null) return;
        Object parent = pref.getMethod("getParent").invoke(usb);
        if (parent == null) return;
        Context ctx = (Context) pref.getMethod("getContext").invoke(usb);
        Object row = group.getMethod("findPreference", CharSequence.class).invoke(parent, KEY);
        if (row == null) {
            row = dropdown.getConstructor(Context.class).newInstance(ctx);
            pref.getMethod("setPersistent", boolean.class).invoke(row, false);
            pref.getMethod("setKey", String.class).invoke(row, KEY);
            pref.getMethod("setTitle", CharSequence.class).invoke(row, TITLE);
            int order = (int) pref.getMethod("getOrder").invoke(usb);
            if (order < Integer.MAX_VALUE) pref.getMethod("setOrder", int.class).invoke(row, order + 1);
            dropdown.getMethod("setEntries", CharSequence[].class).invoke(row, (Object) NAMES);
            dropdown.getMethod("setEntryValues", CharSequence[].class)
                    .invoke(row, (Object) new String[]{"0", "1"});
            Object change = Proxy.newProxyInstance(listener.getClassLoader(), new Class<?>[]{listener},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "onPreferenceChange" -> save(ctx, usb, args[1]);
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        default -> "TetherNcm";
                    });
            pref.getMethod("setOnPreferenceChangeListener", listener).invoke(row, change);
            sync(ctx, row);
            group.getMethod("addPreference", pref).invoke(parent, row);
        } else {
            sync(ctx, row);
        }
        updateLock(usb, row);
    }

    void refreshLock(Object usb) {
        if (usb == null) return;
        try {
            Object parent = pref.getMethod("getParent").invoke(usb);
            if (parent == null) return;
            Object row = group.getMethod("findPreference", CharSequence.class).invoke(parent, KEY);
            if (row != null) updateLock(usb, row);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.w("TetherNcm", "Cannot refresh protocol state", e);
        }
    }

    private boolean locked(Object usb) throws ReflectiveOperationException {
        return request.pending() || (boolean) usb.getClass().getMethod("isChecked").invoke(usb);
    }

    private void updateLock(Object usb, Object row) throws ReflectiveOperationException {
        boolean disabled = locked(usb);
        pref.getMethod("setEnabled", boolean.class).invoke(row, !disabled);
        pref.getMethod("setSummary", CharSequence.class).invoke(row, disabled ? LOCKED : null);
    }

    private static int read(Context ctx) {
        return Settings.Global.getInt(ctx.getContentResolver(), SETTING, -1);
    }

    private void sync(Context ctx, Object row) throws ReflectiveOperationException {
        int mode = read(ctx);
        dropdown.getMethod("setValue", String.class).invoke(row, Integer.toString(mode));
    }

    private boolean save(Context ctx, Object usb, Object value) {
        if (!"0".equals(value) && !"1".equals(value)) return false;
        int choice = Integer.parseInt((String) value);
        try {
            if (read(ctx) == choice) return true;
            if (locked(usb)) {
                toast(ctx, LOCKED);
                return false;
            }
            if (Settings.Global.putInt(ctx.getContentResolver(), SETTING, choice)
                    && read(ctx) == choice) {
                Log.i("TetherNcm", "Selected " + NAMES[choice]);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.e("TetherNcm", "Protocol update failed", e);
        }
        toast(ctx, "协议保存失败");
        return false;
    }

    private static void toast(Context ctx, String text) {
        Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show();
    }
}
