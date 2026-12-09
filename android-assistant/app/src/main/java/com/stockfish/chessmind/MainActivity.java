package com.stockfish.chessmind;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int REQUEST_OVERLAY = 410;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        showHome();
    }

    private void showHome() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 32, 24, 24);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);

        TextView title = new TextView(this);
        title.setText("نَبْراس");
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView info = new TextView(this);
        info.setText("نَبْراس — Nibras Chess AI\nعقل Stockfish محلي وواجهة عربية للتحكم.\n\nامنح الصلاحيات التي تحتاجها فقط. التقاط الشاشة يتطلب موافقة أندرويد في كل جلسة، وبعد معايرة زوايا الرقعة يأخذ التطبيق عينات بصرية من المربعات الـ64. لا يصنف القطع من الصورة بعد.\n\nقراءة وضعية الشطرنج تعتمد حالياً على FEN التي تكشفها اللعبة في نصوص إمكانية الوصول؛ لا تستخدم عينات الصورة وحدها لتنفيذ النقلات.");
        info.setTextSize(16);
        info.setPadding(0, 22, 0, 22);
        root.addView(info);

        Button overlay = new Button(this);
        overlay.setText("السماح بالظهور فوق التطبيقات");
        overlay.setOnClickListener(v -> requestOverlayPermission());
        root.addView(overlay, new LinearLayout.LayoutParams(-1, -2));

        Button accessibility = new Button(this);
        accessibility.setText("فتح إعدادات إمكانية الوصول");
        accessibility.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(accessibility, new LinearLayout.LayoutParams(-1, -2));

        Button capture = new Button(this);
        capture.setText("السماح بالتقاط شاشة اللعبة");
        capture.setOnClickListener(v -> startActivity(new Intent(this, ScreenCaptureActivity.class)));
        root.addView(capture, new LinearLayout.LayoutParams(-1, -2));

        Button start = new Button(this);
        start.setText("إظهار الواجهة العائمة");
        start.setOnClickListener(v -> {
            if (Settings.canDrawOverlays(this)) startOverlay();
            else requestOverlayPermission();
        });
        root.addView(start, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
    }

    private void requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            startOverlay();
            return;
        }
        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        startActivityForResult(intent, REQUEST_OVERLAY);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OVERLAY) {
            if (Settings.canDrawOverlays(this)) startOverlay();
        }
    }

    private void startOverlay() {
        Intent intent = new Intent(this, FloatingAssistantService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent);
        else startService(intent);
        finish();
    }
}
