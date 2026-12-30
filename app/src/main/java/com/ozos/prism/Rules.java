package com.ozos.prism;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Regra automática: sobe limites de FPS escritos em arquivos de configuração. */
final class Rules {
    private static final Pattern FPS = Pattern.compile(
            "(?im)([\\w.]*(?:fps|frame_?rate)[\\w.]*[\"']?\\s*[:=]\\s*[\"']?)(\\d{2})(?![\\d.])");

    static String unlockFps(String text) {
        Matcher m = FPS.matcher(text);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            int value = Integer.parseInt(m.group(2));
            String next = value >= 20 && value < 60 ? "60" : m.group(2);
            m.appendReplacement(out, Matcher.quoteReplacement(m.group(1) + next));
        }
        m.appendTail(out);
        return out.toString();
    }
}
