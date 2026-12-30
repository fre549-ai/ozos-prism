package com.ozos.prism;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int GREEN = 0xFF39FF88, ORANGE = 0xFFFF7A1A, CYAN = 0xFF00F0FF;
    private static final String INSTALL = "com.ozos.prism.INSTALL";

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LinearLayout page;
    private ApkProject project;
    private String status = "Escolha um APK para começar.";
    private boolean busy;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF050507);
        frame.addView(new ParticlesView(this));
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(12), dp(20), dp(20));
        scroll.addView(page);
        frame.addView(scroll);
        setContentView(frame);
        render();
    }

    private void render() {
        page.removeAllViews();
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.face);
        page.addView(logo, new LinearLayout.LayoutParams(-1, dp(90)));
        page.addView(label("OZOS PRISM  •  APK LAB", 22, GREEN));
        page.addView(label(status, 14, 0xFFFFFFFF));
        if (busy) return;

        button("1. ESCOLHER APK", CYAN, () -> startActivityForResult(
                new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1));
        if (project != null) {
            button("2. DESBLOQUEAR FPS (60)", ORANGE, () -> {
                int count = project.unlockFps();
                status = count == 0 ? "Nenhum limite de FPS reconhecido. Edite manualmente."
                        : count + " arquivo(s) alterado(s).";
                render();
            });
            button("EDITAR GRÁFICOS (" + project.files.size() + " arquivos)", ORANGE, this::pick);
            button("3. GERAR E INSTALAR", GREEN, this::buildAndInstall);
        }
        String game = getPreferences(MODE_PRIVATE).getString("game", null);
        if (game != null) {
            Intent launch = getPackageManager().getLaunchIntentForPackage(game);
            if (launch != null) button("▶ JOGAR", GREEN, () -> startActivity(launch));
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != 1 || result != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        work("Analisando o APK...", () -> {
            File file = new File(getCacheDir(), "input.apk");
            try (InputStream in = getContentResolver().openInputStream(uri);
                 OutputStream out = new FileOutputStream(file)) {
                ApkProject.copy(in, out);
            }
            ApkProject loaded = new ApkProject(file);
            runOnUiThread(() -> project = loaded);
            return loaded.files.isEmpty()
                    ? "Nenhuma configuração gráfica em texto foi encontrada neste APK."
                    : loaded.files.size() + " arquivo(s) com ajustes de gráfico ou FPS.";
        });
    }

    private void pick() {
        String[] names = project.files.keySet().toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Arquivos de configuração")
                .setItems(names, (d, i) -> edit(names[i])).show();
    }

    private void edit(String name) {
        EditText editor = new EditText(this);
        editor.setText(project.text(name));
        editor.setTextSize(12);
        new AlertDialog.Builder(this).setTitle(name).setView(editor)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (d, w) -> {
                    project.changes.put(name, editor.getText().toString());
                    status = "Alteração guardada: " + name;
                    render();
                }).show();
    }

    private void buildAndInstall() {
        if (!getPackageManager().canRequestPackageInstalls()) {
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        work("Gerando e assinando...", () -> {
            File apk = project.build(getCacheDir());
            PackageInfo info = getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
            if (info == null) return "O APK gerado não pôde ser lido.";
            getPreferences(MODE_PRIVATE).edit().putString("pending", info.packageName).apply();
            PackageInstaller installer = getPackageManager().getPackageInstaller();
            int id = installer.createSession(new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL));
            try (PackageInstaller.Session session = installer.openSession(id)) {
                try (InputStream in = new java.io.FileInputStream(apk);
                     OutputStream out = session.openWrite("base", 0, apk.length())) {
                    ApkProject.copy(in, out);
                    session.fsync(out);
                }
                Intent done = new Intent(this, MainActivity.class).setAction(INSTALL);
                int flags = android.os.Build.VERSION.SDK_INT >= 31
                        ? PendingIntent.FLAG_MUTABLE : 0;
                session.commit(PendingIntent.getActivity(this, id, done, flags).getIntentSender());
            }
            return "Confirme a instalação.";
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (!INSTALL.equals(intent.getAction())) return;
        int code = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1);
        if (code == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            startActivity((Intent) intent.getParcelableExtra(Intent.EXTRA_INTENT));
            return;
        }
        if (code == PackageInstaller.STATUS_SUCCESS) {
            getPreferences(MODE_PRIVATE).edit().putString("game",
                    getPreferences(MODE_PRIVATE).getString("pending", null)).apply();
            status = "Instalado. Toque em JOGAR.";
        } else {
            status = "Não instalou: " + intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    + "\nSe o original está instalado, desinstale antes (os dados dele serão apagados).";
        }
        render();
    }

    private interface Job {
        String run() throws Exception;
    }

    private void work(String message, Job job) {
        busy = true;
        status = message;
        render();
        worker.execute(() -> {
            String result;
            try {
                result = job.run();
            } catch (Exception | OutOfMemoryError e) {
                result = "Falhou: " + e;
            }
            String shown = result;
            runOnUiThread(() -> {
                busy = false;
                status = shown;
                render();
            });
        });
    }

    private void button(String value, int color, Runnable action) {
        TextView view = label(value, 16, color);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(0xE6121218);
        shape.setCornerRadius(dp(14));
        shape.setStroke(dp(2), color);
        view.setBackground(shape);
        view.setPadding(dp(16), dp(14), dp(16), dp(14));
        view.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(10), 0, 0);
        page.addView(view, params);
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(android.view.Gravity.CENTER);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
