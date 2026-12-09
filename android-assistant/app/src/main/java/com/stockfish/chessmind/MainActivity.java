package com.stockfish.chessmind;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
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
        root.setPadding(28, 36, 28, 28);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setLayoutDirection(ViewDirection.RTL);

        TextView title = new TextView(this);
        title.setText("مساعد الشطرنج");
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView info = new TextView(this);
        info.setText("مساعد عائم يعمل مع ألعاب الشطرنج دون إنترنت.\n\nالنسخة الأولى تجهز الواجهة والصلاحيات. تحليل الرقعة واللعب التلقائي سيضافان في المراحل التالية.");
        info.setTextSize(17);
        info.setPadding(0, 24, 0, 24);
        root.addView(info);

        Button overlay = new Button(this);
        overlay.setText("السماح بالظهور فوق التطبيقات");
        overlay.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(i, REQUEST_OVERLAY);
            } else startOverlay();
        });
        root.addView(overlay, new LinearLayout.LayoutParams(-1, -2));

        Button accessibility = new Button(this);
        accessibility.setText("فتح إعدادات إمكانية الوصول");
        accessibility.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(accessibility, new LinearLayout.LayoutParams(-1, -2));

        Button start = new Button(this);
        start.setText("إظهار الواجهة العائمة");
        start.setOnClickListener(v -> {
            if (Settings.canDrawOverlays(this)) startOverlay();
            else {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(i, REQUEST_OVERLAY);
            }
        });
        root.addView(start, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    private void startOverlay() {
        startService(new Intent(this, FloatingAssistantService.class));
        finish();
    }

    private static final class ViewDirection {
        static final int RTL = android.view.View.LAYOUT_DIRECTION_RTL;
    }
}
