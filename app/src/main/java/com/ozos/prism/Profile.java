package com.ozos.prism;

import java.util.LinkedHashMap;
import java.util.Map;

/** Perfis de aparelho. Campo nulo significa "manter o valor real". */
final class Profile {
    final String name, manufacturer, model, socModel, renderer;

    private Profile(String name, String manufacturer, String model, String socModel, String renderer) {
        this.name = name;
        this.manufacturer = manufacturer;
        this.model = model;
        this.socModel = socModel;
        this.renderer = renderer;
    }

    static final Profile[] ALL = {
            new Profile("Desligado (meu aparelho)", null, null, null, null),
            new Profile("Galaxy S26 Ultra · Adreno 840", "samsung", "SM-S948B", "SM8850", "Adreno (TM) 840"),
            new Profile("REDMAGIC 11 Pro · Adreno 840", "nubia", "NX809J", "SM8850", "Adreno (TM) 840"),
            new Profile("Só GPU Adreno 850 (modelo continua o seu)", null, null, "SM8975", "Adreno (TM) 850"),
            new Profile("Só GPU Adreno 845 (modelo continua o seu)", null, null, "SM8950", "Adreno (TM) 845"),
    };

    Map<String, String> properties() {
        Map<String, String> map = new LinkedHashMap<>();
        for (String part : new String[]{"", "system.", "vendor.", "odm.", "product."}) {
            if (manufacturer != null) {
                map.put("ro.product." + part + "manufacturer", manufacturer);
                map.put("ro.product." + part + "brand", manufacturer);
            }
            if (model != null) map.put("ro.product." + part + "model", model);
        }
        if (socModel != null) {
            map.put("ro.soc.model", socModel);
            map.put("ro.soc.manufacturer", "QTI");
        }
        return map;
    }
}
