package com.ozos.prism;

import android.app.Application;
import android.content.Context;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.configuration.AppLifecycleCallback;
import top.niunaijun.blackbox.app.configuration.ClientConfiguration;

public class PrismApp extends Application {
    static final String PREFS = "ozos";
    private boolean engineReady;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        String process = Report.processName();
        if (process.endsWith(":report")) return;
        boolean main = process.equals(base.getPackageName());
        if (main) Report.watch(base);
        try {
            startEngine(base);
        } catch (Throwable error) {
            Report.show(base, "Motor falhou ao iniciar", error);
            return;
        }
        engineReady = true;
        if (main) Report.catchCrashes(base);
    }

    private void startEngine(Context base) {
        // Lido aqui, antes do motor redirecionar o armazenamento do processo.
        int saved = base.getSharedPreferences(PREFS, MODE_PRIVATE).getInt("profile", 0);
        Profile profile = Profile.ALL[saved >= 0 && saved < Profile.ALL.length ? saved : 0];

        BlackBoxCore.get().closeCodeInit();
        BlackBoxCore.get().onBeforeMainApplicationAttach(this, base);
        BlackBoxCore.get().doAttachBaseContext(base, new ClientConfiguration() {
            @Override
            public String getHostPackageName() {
                return base.getPackageName();
            }

            @Override
            public boolean isEnableDaemonService() {
                return false;
            }
        });
        BlackBoxCore.get().addAppLifecycleCallback(new AppLifecycleCallback() {
            @Override
            public void beforeCreateApplication(String packageName, String processName,
                                                Context context, int userId) {
                Spoof.apply(profile);
            }
        });
        BlackBoxCore.get().onAfterMainApplicationAttach(this, base);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (engineReady) BlackBoxCore.get().doCreate();
    }
}
