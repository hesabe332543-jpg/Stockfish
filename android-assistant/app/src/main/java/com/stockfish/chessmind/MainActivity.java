package com.stockfish.chessmind;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;

/** Arabic dashboard for Nibras. Permissions are requested only when the user starts a feature. */
public class MainActivity extends Activity {
    private static final int REQUEST_OVERLAY = 410;
    private static final int NAVY = Color.rgb(20, 36, 58);
    private static final int NAVY_LIGHT = Color.rgb(37, 57, 82);
    private static final int GOLD = Color.rgb(217, 181, 109);
    private static final int PAPER = Color.rgb(246, 244, 238);
    private static final int TEXT = Color.rgb(35, 48, 65);
    private static final int MUTED = Color.rgb(105, 116, 128);
    private static final int GREEN = Color.rgb(36, 128, 89);
    private static final int RED = Color.rgb(177, 77, 66);

    private TextView overlayStatus;
    private TextView accessibilityStatus;
    private TextView engineStatus;
    private TextView visionStatus;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        showHome();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshPermissionStatus();
    }

    private void showHome() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(PAPER);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(18), dp(22), dp(18), dp(26));
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(22), dp(24), dp(22), dp(24));
        hero.setBackground(gradient(NAVY, NAVY_LIGHT, GOLD, 22));
        root.addView(hero, fullWidth());

        TextView brand = text("نِبراس", 30, Color.WHITE, true);
        hero.addView(brand, fullWidth());
        TextView tagline = text("مساعد الشطرنج الذكي", 17, GOLD, true);
        tagline.setPadding(0, dp(4), 0, 0);
        hero.addView(tagline, fullWidth());
        TextView intro = text("واجهة عربية لمساعد شطرنج محلي. تحليل Stockfish يتاح بعد تضمين ملفاته المتوافقة، ويمكن استخدام النافذة العائمة عندما تكون اللعبة مدعومة.", 14,
                0xFFE3EAF2, false);
        intro.setPadding(0, dp(14), 0, 0);
        intro.setLineSpacing(dp(3), 1.0f);
        hero.addView(intro, fullWidth());

        addSectionTitle(root, "حالة التجهيز");
        LinearLayout setupCard = card(root);
        overlayStatus = addStatusRow(setupCard, "الظهور فوق التطبيقات");
        accessibilityStatus = addStatusRow(setupCard, "خدمة إمكانية الوصول");
        engineStatus = addStatusRow(setupCard, "ملفات Stockfish وNNUE");
        visionStatus = addStatusRow(setupCard, "نموذج تمييز القطع");
        addStatusRow(setupCard, "التقاط الشاشة", "يُطلب إذن جديد لكل جلسة");
        TextView permissionHint = text("لن يطلب نِبراس أي صلاحية تلقائياً. فعّل ما تحتاجه فقط، ويمكنك إيقاف الخدمات من إعدادات أندرويد.", 13, MUTED, false);
        permissionHint.setPadding(0, dp(12), 0, 0);
        setupCard.addView(permissionHint, fullWidth());

        addSectionTitle(root, "التشغيل");
        LinearLayout actions = card(root);
        addButton(actions, "إظهار المساعد العائم", true, v -> {
            if (Settings.canDrawOverlays(this)) startOverlay();
            else requestOverlayPermission();
        });
        addButton(actions, "تفعيل خدمة إمكانية الوصول", false,
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        addButton(actions, "بدء جلسة التقاط الشاشة", false,
                v -> startActivity(new Intent(this, ScreenCaptureActivity.class)));

        addSectionTitle(root, "وحدة الرؤية");
        LinearLayout visionCard = card(root);
        TextView visionTitle = text("ميزة اختيارية قيد التجهيز", 16, NAVY, true);
        visionCard.addView(visionTitle, fullWidth());
        TextView visionDescription = text(
                "تمييز القطع من الصور لن يكون شرطاً لتشغيل بقية التطبيق. حالياً يعتمد التعرف على وضعية اللعبة على بيانات FEN التي توفرها خدمة إمكانية الوصول. سنضيف نموذج الرؤية بعد تدريبه واختباره على صور حقيقية، ولن يسمح التطبيق بالتخمين عند عدم التأكد.",
                13, MUTED, false);
        visionDescription.setPadding(0, dp(8), 0, 0);
        visionDescription.setLineSpacing(dp(3), 1.0f);
        visionCard.addView(visionDescription, fullWidth());

        addSectionTitle(root, "مهم قبل الاستخدام");
        LinearLayout safetyCard = card(root);
        TextView safety = text(
                "قد لا تعمل كل الألعاب مع نِبراس؛ يجب أن تعرض اللعبة معلومات الوضعية في شجرة إمكانية الوصول، كما تتطلب إحداثيات اللمس معايرة الرقعة. لا يبدأ اللعب التلقائي إلا بعد تفعيلك له، وأي وضعية غير واضحة تؤدي إلى إيقاف التنفيذ.",
                13, TEXT, false);
        safety.setLineSpacing(dp(3), 1.0f);
        safetyCard.addView(safety, fullWidth());

        TextView footer = text("نِبراس • نسخة تطوير 0.1.0", 12, MUTED, false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(20), 0, dp(4));
        root.addView(footer, fullWidth());

        setContentView(scroll);
        refreshPermissionStatus();
    }

    private void addSectionTitle(LinearLayout parent, String value) {
        TextView heading = text(value, 17, NAVY, true);
        heading.setPadding(dp(2), dp(20), dp(2), dp(9));
        parent.addView(heading, fullWidth());
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        panel.setPadding(dp(16), dp(15), dp(16), dp(15));
        panel.setBackground(rounded(Color.WHITE, 0xFFE3DED2, 18));
        parent.addView(panel, fullWidth());
        return panel;
    }

    private TextView addStatusRow(LinearLayout parent, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));

        TextView name = text(label, 14, TEXT, false);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));

        TextView value = text("جارٍ الفحص", 12, MUTED, true);
        value.setGravity(Gravity.CENTER);
        value.setPadding(dp(10), dp(5), dp(10), dp(5));
        value.setBackground(rounded(PAPER, 0xFFE3DED2, 20));
        row.addView(value, new LinearLayout.LayoutParams(-2, -2));
        parent.addView(row, fullWidth());
        return value;
    }

    private void addStatusRow(LinearLayout parent, String label, String valueText) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));
        TextView name = text(label, 14, TEXT, false);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = text(valueText, 12, MUTED, false);
        row.addView(value, new LinearLayout.LayoutParams(-2, -2));
        parent.addView(row, fullWidth());
    }

    private void addButton(LinearLayout parent, String label, boolean primary,
                          View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(50));
        button.setPadding(dp(14), dp(8), dp(14), dp(8));
        button.setTextColor(primary ? NAVY : NAVY_LIGHT);
        button.setBackground(rounded(primary ? GOLD : PAPER,
                primary ? GOLD : 0xFFD8D2C6, 14));
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = fullWidth();
        lp.setMargins(0, dp(5), 0, dp(5));
        parent.addView(button, lp);
    }

    private void refreshPermissionStatus() {
        if (overlayStatus != null) {
            boolean granted = Settings.canDrawOverlays(this);
            setStatus(overlayStatus, granted, granted ? "مفعّل" : "مطلوب");
        }
        if (accessibilityStatus != null) {
            boolean enabled = isAccessibilityEnabled();
            setStatus(accessibilityStatus, enabled, enabled ? "مفعّلة" : "غير مفعّلة");
        }
        if (engineStatus != null) {
            boolean included = hasPackagedEngine();
            setStatus(engineStatus, included, included ? "الملفات موجودة" : "غير مضمّنة بعد");
        }
        if (visionStatus != null) {
            boolean included = hasVisionModel();
            setOptionalStatus(visionStatus, included);
        }
    }

    private boolean hasPackagedEngine() {
        try {
            String[] entries = getAssets().list("engine");
            if (entries == null) return false;
            boolean hasNetwork = false;
            for (String entry : entries) {
                if (entry.endsWith(".nnue")) hasNetwork = true;
            }
            if (!hasNetwork) return false;
            for (String abi : Build.SUPPORTED_ABIS) {
                try (InputStream binary = getAssets().open("engine/" + abi + "/stockfish")) {
                    if (binary.read() >= 0) return true;
                } catch (IOException ignored) {
                    // Try the next ABI packaged for this device.
                }
            }
        } catch (IOException ignored) {
            return false;
        }
        return false;
    }

    private boolean hasVisionModel() {
        try (InputStream model = getAssets().open("vision/piece-classifier.tflite")) {
            return model.read() >= 0;
        } catch (IOException missingModel) {
            return false;
        }
    }

    private void setOptionalStatus(TextView view, boolean installed) {
        view.setText(installed ? "ملف موجود • يحتاج تحقق" : "إضافة اختيارية لاحقاً");
        view.setTextColor(installed ? GREEN : MUTED);
        view.setBackground(rounded(installed ? 0xFFE7F3EC : PAPER,
                installed ? 0xFFC8E3D2 : 0xFFE3DED2, 20));
    }

    private void setStatus(TextView view, boolean good, String label) {
        view.setText(label);
        view.setTextColor(good ? GREEN : RED);
        view.setBackground(rounded(good ? 0xFFE7F3EC : 0xFFF9ECEA,
                good ? 0xFFC8E3D2 : 0xFFEBD0CB, 20));
    }

    private boolean isAccessibilityEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        String component = new ComponentName(this, ChessAccessibilityService.class)
                .flattenToString();
        if (enabled != null) {
            for (String entry : enabled.split(":")) {
                if (component.equalsIgnoreCase(entry)) return true;
            }
        }
        return ChessAccessibilityService.isEnabledForThisApp();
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
            refreshPermissionStatus();
            if (Settings.canDrawOverlays(this)) startOverlay();
        }
    }

    private void startOverlay() {
        Intent intent = new Intent(this, FloatingAssistantService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent);
        else startService(intent);
        finish();
    }

    private LinearLayout.LayoutParams fullWidth() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        view.setGravity(Gravity.START);
        return view;
    }

    private GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radiusDp));
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private GradientDrawable gradient(int start, int end, int stroke, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[] {start, end});
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
