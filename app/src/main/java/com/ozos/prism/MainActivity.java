package com.ozos.prism;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.entity.pm.InstallResult;

public class MainActivity extends Activity {
    private static final int GREEN = 0xFF39FF88, ORANGE = 0xFFFF7A1A, PINK = 0xFFFF2BD6,
            CYAN = 0xFF00F0FF, WHITE = 0xFFFFFFFF, GRAY = 0xFF9A9AA8, PANEL = 0xE6121218;
    private static final int USER = 0;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout page;
    private List<ApplicationInfo> clones = new ArrayList<>();
    private String selected;
    private boolean busy;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF050507);
        frame.addView(new ParticlesView(this));
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        page = column();
        page.setPadding(dp(16), dp(10), dp(16), dp(16));
        scroll.addView(page);
        frame.addView(scroll);
        setContentView(frame);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }

    private void refresh() {
        render();
        worker.execute(() -> {
            try {
                List<ApplicationInfo> list =
                        BlackBoxCore.get().getInstalledApplications(0, USER);
                runOnUiThread(() -> {
                    clones = list;
                    render();
                });
            } catch (RuntimeException e) {
                toast("Motor não respondeu: " + e.getMessage());
            }
        });
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PrismApp.PREFS, MODE_PRIVATE);
    }

    private Profile profile() {
        int i = prefs().getInt("profile", 0);
        return Profile.ALL[i >= 0 && i < Profile.ALL.length ? i : 0];
    }

    private void render() {
        page.removeAllViews();

        LinearLayout bar = row();
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.face);
        bar.addView(logo, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView title = text("OZOS PRISM", 22, GREEN, true);
        title.setShadowLayer(20, 0, 0, GREEN);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(tab("▶ Iniciar", v -> launch()));
        bar.addView(tab("⬇ Adicionar", v -> addGame()));
        bar.addView(tab("⚙ Perfil", v -> chooseProfile()));
        bar.addView(tab("ⓘ Sobre", v -> about()));
        page.addView(bar);

        ApplicationInfo game = current();
        LinearLayout hero = panel(GREEN);
        LinearLayout line = row();
        LinearLayout names = column();
        String label = game == null ? "Nenhum jogo" : label(game);
        names.addView(text(label, 28, GREEN, true));
        names.addView(text(busy ? "Clonando, aguarde..." : "Perfil: " + profile().name,
                13, GRAY, false));
        line.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        TextView start = text(game == null ? "＋  ADICIONAR" : "🚀  INICIAR", 17, 0xFF04120A, true);
        start.setBackground(shape(GREEN, GREEN));
        start.setPadding(dp(28), dp(14), dp(28), dp(14));
        start.setOnClickListener(v -> {
            if (current() == null) addGame();
            else launch();
        });
        line.addView(start);
        hero.addView(line);
        page.addView(hero, spaced(-1, 0));

        LinearLayout cards = row();
        cards.setGravity(Gravity.TOP);

        LinearLayout games = panel(PINK);
        games.addView(text("Jogos clonados", 16, WHITE, true));
        if (clones.isEmpty()) games.addView(text("Nenhum ainda", 13, GRAY, false));
        for (ApplicationInfo app : clones) {
            TextView item = text("▸ " + label(app), 14,
                    app.packageName.equals(selected) ? GREEN : WHITE, false);
            item.setPadding(0, dp(8), 0, dp(8));
            item.setOnClickListener(v -> {
                selected = app.packageName;
                render();
            });
            item.setOnLongClickListener(v -> {
                confirmRemove(app);
                return true;
            });
            games.addView(item);
        }
        cards.addView(games, spaced(0, 1));

        LinearLayout device = panel(CYAN);
        device.addView(text("Aparelho que o jogo vê  ›", 16, WHITE, true));
        Profile p = profile();
        device.addView(text(p.renderer == null ? "Real" : p.renderer
                + "\nChip " + p.socModel
                + (p.model == null ? "\nModelo: o seu" : "\nModelo " + p.model), 13, GRAY, false));
        device.setOnClickListener(v -> chooseProfile());
        cards.addView(device, spaced(0, 1));

        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(memory);
        LinearLayout real = panel(ORANGE);
        real.addView(text("Seu aparelho real", 16, WHITE, true));
        real.addView(text(Build.MODEL + String.format(Locale.US, "\nRAM %.1f GB",
                memory.totalMem / (double) (1L << 30)) + "\nAndroid " + Build.VERSION.RELEASE,
                13, GRAY, false));
        cards.addView(real, spaced(0, 1));
        page.addView(cards);
    }

    private ApplicationInfo current() {
        for (ApplicationInfo app : clones) {
            if (app.packageName.equals(selected)) return app;
        }
        return clones.isEmpty() ? null : clones.get(0);
    }

    private String label(ApplicationInfo app) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationInfo(app.packageName, 0).loadLabel(pm).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return app.packageName;
        }
    }

    private void addGame() {
        if (busy) return;
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = new ArrayList<>();
        for (ApplicationInfo app : pm.getInstalledApplications(0)) {
            if ((app.flags & ApplicationInfo.FLAG_SYSTEM) == 0
                    && !app.packageName.equals(getPackageName())) apps.add(app);
        }
        // Jogos primeiro, depois o resto em ordem alfabética.
        apps.sort((a, b) -> {
            boolean ga = a.category == ApplicationInfo.CATEGORY_GAME;
            boolean gb = b.category == ApplicationInfo.CATEGORY_GAME;
            if (ga != gb) return ga ? -1 : 1;
            return label(a).compareToIgnoreCase(label(b));
        });
        String[] names = new String[apps.size()];
        for (int i = 0; i < names.length; i++) names[i] = label(apps.get(i));
        new AlertDialog.Builder(this)
                .setTitle("Clonar para o DualSpace")
                .setItems(names, (d, i) -> clone(apps.get(i).packageName))
                .show();
    }

    private void clone(String packageName) {
        busy = true;
        render();
        worker.execute(() -> {
            String message;
            try {
                InstallResult result =
                        BlackBoxCore.get().installPackageAsUser(packageName, USER);
                message = result.success ? "Jogo adicionado" : "Falhou: " + result.msg;
            } catch (RuntimeException e) {
                message = "Falhou: " + e.getMessage();
            }
            String shown = message;
            runOnUiThread(() -> {
                busy = false;
                selected = packageName;
                toast(shown);
                refresh();
            });
        });
    }

    private void launch() {
        ApplicationInfo app = current();
        if (app == null || busy) {
            toast("Adicione um jogo primeiro");
            return;
        }
        toast("Abrindo " + label(app));
        worker.execute(() -> {
            try {
                // Reinicia o clone para o perfil escolhido valer.
                BlackBoxCore.get().stopPackage(app.packageName, USER);
                if (!BlackBoxCore.get().launchApk(app.packageName, USER)) {
                    toast("Não foi possível abrir este jogo");
                }
            } catch (RuntimeException e) {
                toast("Erro ao abrir: " + e.getMessage());
            }
        });
    }

    private void confirmRemove(ApplicationInfo app) {
        new AlertDialog.Builder(this)
                .setTitle("Remover " + label(app) + "?")
                .setMessage("Apaga o clone e os dados salvos dentro dele.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Remover", (d, w) -> worker.execute(() -> {
                    BlackBoxCore.get().uninstallPackageAsUser(app.packageName, USER);
                    runOnUiThread(this::refresh);
                }))
                .show();
    }

    private void chooseProfile() {
        String[] names = new String[Profile.ALL.length];
        for (int i = 0; i < names.length; i++) names[i] = Profile.ALL[i].name;
        new AlertDialog.Builder(this)
                .setTitle("O jogo vai pensar que é...")
                .setSingleChoiceItems(names, prefs().getInt("profile", 0), (d, i) -> {
                    prefs().edit().putInt("profile", i).apply();
                    d.dismiss();
                    render();
                })
                .show();
    }

    private void about() {
        new AlertDialog.Builder(this)
                .setTitle("Ozos Prism 0.2")
                .setMessage("Motor de virtualização: NewBlackbox (Apache 2.0), modificado.\n\n"
                        + "Segure o nome de um jogo para remover o clone.\n"
                        + "Trocar a GPU libera opções, mas não aumenta a potência do celular.")
                .show();
    }

    private void toast(String message) {
        runOnUiThread(() -> Toast.makeText(this, message, Toast.LENGTH_LONG).show());
    }

    private TextView tab(String value, View.OnClickListener click) {
        TextView view = text(value, 14, WHITE, true);
        view.setPadding(dp(12), dp(12), dp(12), dp(12));
        view.setOnClickListener(click);
        return view;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        return view;
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private LinearLayout row() {
        LinearLayout view = new LinearLayout(this);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private LinearLayout panel(int glow) {
        LinearLayout view = column();
        view.setBackground(shape(PANEL, (glow & 0x00FFFFFF) | 0x99000000));
        view.setPadding(dp(18), dp(16), dp(18), dp(16));
        return view;
    }

    private GradientDrawable shape(int fill, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(14));
        shape.setStroke(dp(1), stroke);
        return shape;
    }

    private LinearLayout.LayoutParams spaced(int width, float weight) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, -2, weight);
        params.setMargins(dp(4), dp(8), dp(4), 0);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
