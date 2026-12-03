package com.local.aadaynight;

import android.util.Log;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Inverts the day/night sensor value that the car head unit sends to Android Auto.
 *
 * Why: the Proton e.MAS 5 head unit (reports itself as "X50 2025", SW SWE22HR0807H0AEJ.00785)
 * sends night=true when its theme is Day and night=false when its theme is Night.
 *
 * Where (Android Auto 18.1.664444, obfuscated names):
 *   class jau implements the day/night sensor listener.
 *   jau.b(CarSensorEvent ev): if ev.b == 9 (night sensor) it stores ev.e[0] (1 = night) and
 *   calls d("SENSOR") -> "updateDayNightMode(source=SENSOR)".
 *
 * The hook flips ev.e[0] (0 <-> 1) for type-9 events before jau.b runs. If the names are not
 * found (e.g. after an Android Auto update) it only logs and changes nothing.
 */
public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "AADayNightFix";
    private static final String AA_PKG = "com.google.android.projection.gearhead";
    private static final String LISTENER_CLASS = "jau";
    private static final String LISTENER_METHOD = "b";
    private static final String EVENT_CLASS = "com.google.android.gms.car.CarSensorEvent";
    private static final String FIELD_TYPE = "b";
    private static final String FIELD_BYTES = "e";
    private static final int SENSOR_TYPE_NIGHT = 9;

    /** Byte arrays we already flipped, so an event seen by two listeners is flipped once. */
    private static final Set<byte[]> FLIPPED =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<byte[], Boolean>()));

    private static void log(String msg) {
        Log.i(TAG, msg);
        XposedBridge.log(TAG + ": " + msg);
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!AA_PKG.equals(lpparam.packageName)) return;

        Class<?> eventCls = XposedHelpers.findClassIfExists(EVENT_CLASS, lpparam.classLoader);
        Class<?> listenerCls = XposedHelpers.findClassIfExists(LISTENER_CLASS, lpparam.classLoader);
        if (eventCls == null || listenerCls == null) {
            log("classes not found in " + lpparam.processName + " (eventCls=" + eventCls
                    + ", listenerCls=" + listenerCls + "); not hooking");
            return;
        }

        // Sanity check: jau must have b(CarSensorEvent) and f()Z, so we hook the right class.
        Method target;
        try {
            target = listenerCls.getDeclaredMethod(LISTENER_METHOD, eventCls);
            Method f = listenerCls.getDeclaredMethod("f");
            if (f.getReturnType() != boolean.class) throw new NoSuchMethodException("f() not boolean");
            eventCls.getDeclaredField(FIELD_TYPE);
            eventCls.getDeclaredField(FIELD_BYTES);
        } catch (Throwable t) {
            log("signature check failed in " + lpparam.processName + ": " + t + "; not hooking");
            return;
        }

        XposedBridge.hookMethod(target, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    Object ev = param.args[0];
                    if (ev == null) return;
                    if (XposedHelpers.getIntField(ev, FIELD_TYPE) != SENSOR_TYPE_NIGHT) return;
                    byte[] data = (byte[]) XposedHelpers.getObjectField(ev, FIELD_BYTES);
                    if (data == null || data.length == 0) return;
                    if (FLIPPED.contains(data)) return; // already flipped for another listener
                    byte in = data[0];
                    if (in != 0 && in != 1) {
                        log("unexpected night value " + in + "; leaving unchanged");
                        return;
                    }
                    byte[] out = data.clone();
                    out[0] = (byte) (in == 1 ? 0 : 1);
                    FLIPPED.add(out);
                    XposedHelpers.setObjectField(ev, FIELD_BYTES, out);
                    log("car night=" + (in == 1) + " -> inverted to night=" + (out[0] == 1));
                } catch (Throwable t) {
                    log("hook error (event left unchanged): " + t);
                }
            }
        });
        log("hooked " + LISTENER_CLASS + "." + LISTENER_METHOD + " in " + lpparam.processName);
    }
}
