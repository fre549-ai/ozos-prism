package com.ozos.prism;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

/** Mostra falhas e travamentos de abertura na tela, em vez de deixar tudo preto. */
final class Report {
    static final String EXTRA = "report";
    static volatile boolean drawn;

    static String processName() {
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/self/cmdline"))) {
            String line = reader.readLine();
            return line == null ? "" : line.trim();
        } catch (IOException e) {
            return "";
        }
    }

    static void show(Context context, String title, Throwable error) {
        open(context, title + "\n\n" + Log.getStackTraceString(error));
    }

    static void catchCrashes(Context context) {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            show(context, "O app travou (" + thread.getName() + ")", error);
            Process.killProcess(Process.myPid());
        });
    }

    /** Se nada for desenhado em 10 s, mostra onde a thread principal está parada. */
    static void watch(Context context) {
        Thread watcher = new Thread(() -> {
            try {
                Thread.sleep(10_000);
            } catch (InterruptedException e) {
                return;
            }
            if (drawn) return;
            StringBuilder text = new StringBuilder("A tela não abriu em 10 s. Parado em:\n\n");
            for (StackTraceElement frame : Looper.getMainLooper().getThread().getStackTrace()) {
                text.append("at ").append(frame).append('\n');
            }
            open(context, text.toString());
        });
        watcher.setDaemon(true);
        watcher.start();
    }

    private static void open(Context context, String text) {
        String full = Build.MANUFACTURER + " " + Build.MODEL + " · Android "
                + Build.VERSION.RELEASE + "\n" + text;
        Log.e("OzosReport", full);
        context.startActivity(new Intent()
                .setClassName(context.getPackageName(), ReportActivity.class.getName())
                .putExtra(EXTRA, full.length() > 20000 ? full.substring(0, 20000) : full)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }
}
