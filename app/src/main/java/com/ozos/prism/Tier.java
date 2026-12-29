package com.ozos.prism;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Estimativa por faixa de hardware. Não é medição de desempenho dentro dos jogos. */
public enum Tier {
    DESCONHECIDO, BAIXO, MEDIO, ALTO, ULTRA;

    private static final Pattern ADRENO =
            Pattern.compile("Adreno\\D*(\\d{3})", Pattern.CASE_INSENSITIVE);

    public static Tier estimate(String renderer, double ramGiB) {
        if (renderer == null) return DESCONHECIDO;
        Matcher m = ADRENO.matcher(renderer);
        if (!m.find()) return DESCONHECIDO;
        int n = Integer.parseInt(m.group(1));
        Tier t;
        if (n >= 730) t = ULTRA;
        else if (n == 725 || (n >= 640 && n < 700)) t = ALTO;
        else if (n >= 610) t = MEDIO;
        else t = BAIXO;
        // A RAM reportada é menor que a anunciada (6 GB aparece como ~5,5).
        if (ramGiB < 5.0 && t.compareTo(MEDIO) > 0) t = MEDIO;
        else if (ramGiB < 7.0 && t.compareTo(ALTO) > 0) t = ALTO;
        return t;
    }
}
