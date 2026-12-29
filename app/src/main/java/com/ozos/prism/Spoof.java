package com.ozos.prism;

import android.os.Build;
import android.util.Log;

import java.lang.reflect.Field;
import java.util.Map;

import top.niunaijun.blackbox.core.NativeCore;

/** Aplica o perfil dentro do processo do jogo, antes de o jogo iniciar. */
final class Spoof {
    static void apply(Profile profile) {
        if (profile.renderer == null) return;
        set("MANUFACTURER", profile.manufacturer);
        set("BRAND", profile.manufacturer);
        set("MODEL", profile.model);
        if (Build.VERSION.SDK_INT >= 31) {
            set("SOC_MODEL", profile.socModel);
            set("SOC_MANUFACTURER", "QTI");
        }
        Map<String, String> props = profile.properties();
        NativeCore.setSpoof(props.keySet().toArray(new String[0]),
                props.values().toArray(new String[0]), profile.renderer);
    }

    private static void set(String name, String value) {
        if (value == null) return;
        try {
            Field field = Build.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(null, value);
        } catch (ReflectiveOperationException e) {
            Log.w("OzosSpoof", "Build." + name + " não foi trocado", e);
        }
    }
}
