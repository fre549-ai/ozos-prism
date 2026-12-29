package com.ozos.prism;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int CYAN = 0xFF00F0FF, PINK = 0xFFFF2BD6,
            RED = 0xFFFF2B4E, GREEN = 0xFF39FF88, BG = 0xFF07060F;
    private static final String[] PROFILES = {
            "Adreno 850", "Adreno 845", "Adreno 840", "Adreno 830", "Adreno 750"};

    private LinearLayout root;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFitsSystemWindows(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(32));
        scroll.addView(root);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        root.removeAllViews();

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_face);
        root.addView(logo, new LinearLayout.LayoutParams(-1, dp(140)));
        TextView title = text("OZOS PRISM", 32, CYAN);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.2f);
        title.setShadowLayer(24, 0, 0, CYAN);
        root.addView(title);

        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(memory);
        double ram = memory.totalMem / (double) (1L << 30);
        String gpu = GpuProbe.renderer();
        Tier tier = Tier.estimate(gpu, ram);

        String device = "GPU: " + (gpu == null ? "não lida" : gpu)
                + "\nAparelho: " + Build.MANUFACTURER + " " + Build.MODEL
                + String.format(Locale.US, "\nRAM: %.1f GB", ram)
                + "\nAndroid: " + Build.VERSION.RELEASE
                + "\nTemperatura: " + thermal();
        card("SEU HARDWARE", device, CYAN, null);

        String verdict = tier == Tier.DESCONHECIDO
                ? "GPU fora da tabela, sem estimativa."
                : "Faixa " + tier.name() + "\nEstimativa pelo hardware, não é teste dentro do jogo.";
        card("GRÁFICO ESTIMADO", verdict, tier == Tier.ULTRA ? GREEN : PINK, null);

        SharedPreferences prefs = getPreferences(MODE_PRIVATE);
        String profile = prefs.getString("profile", PROFILES[0]);
        card("PERFIL DO DUALSPACE  ▸ toque",
                profile + "\nSalvo, mas AINDA NÃO aplicado aos jogos.", RED,
                v -> new AlertDialog.Builder(this)
                        .setTitle("Escolha a Adreno")
                        .setItems(PROFILES, (d, i) -> {
                            prefs.edit().putString("profile", PROFILES[i]).apply();
                            render();
                        })
                        .show());

        root.addView(text("SEUS JOGOS", 18, PINK));
        List<ApplicationInfo> games = games();
        if (games.isEmpty()) {
            root.addView(text("Nenhum app marcado como jogo foi encontrado.", 14, Color.LTGRAY));
        }
        for (ApplicationInfo game : games) {
            card(game.loadLabel(getPackageManager()).toString(),
                    "Toque para abrir (normal, fora do DualSpace)", CYAN, v -> {
                        Intent launch =
                                getPackageManager().getLaunchIntentForPackage(game.packageName);
                        if (launch != null) startActivity(launch);
                    });
        }
    }

    private List<ApplicationInfo> games() {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ApplicationInfo> found = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (ResolveInfo info : getPackageManager().queryIntentActivities(query, 0)) {
            ApplicationInfo app = info.activityInfo.applicationInfo;
            if (app.category == ApplicationInfo.CATEGORY_GAME && !seen.contains(app.packageName)) {
                seen.add(app.packageName);
                found.add(app);
            }
        }
        return found;
    }

    private String thermal() {
        if (Build.VERSION.SDK_INT < 29) return "indisponível";
        int status = getSystemService(PowerManager.class).getCurrentThermalStatus();
        if (status == PowerManager.THERMAL_STATUS_NONE) return "normal";
        if (status <= PowerManager.THERMAL_STATUS_MODERATE) return "esquentando";
        return "quente, o sistema está limitando";
    }

    private void card(String title, String body, int color, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(0xFF12101F);
        shape.setCornerRadius(dp(14));
        shape.setStroke(dp(2), color);
        card.setBackground(shape);
        card.addView(text(title, 16, color));
        card.addView(text(body, 14, Color.WHITE));
        if (click != null) card.setOnClickListener(click);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(10), 0, dp(4));
        root.addView(card, params);
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.MONOSPACE, size > 15 ? Typeface.BOLD : Typeface.NORMAL);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
