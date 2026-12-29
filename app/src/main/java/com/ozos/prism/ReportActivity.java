package com.ozos.prism;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class ReportActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        String report = getIntent().getStringExtra(Report.EXTRA);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(0xFF050507);
        column.setFitsSystemWindows(true);
        Button copy = new Button(this);
        copy.setText("COPIAR ERRO");
        copy.setOnClickListener(v -> getSystemService(ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText("Ozos Prism", report)));
        column.addView(copy);
        TextView text = new TextView(this);
        text.setText(report);
        text.setTextColor(0xFF39FF88);
        text.setTextSize(12);
        text.setTextIsSelectable(true);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        column.addView(scroll);
        setContentView(column);
    }
}
