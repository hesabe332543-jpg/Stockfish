package com.stockfish.chessmind;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Four-corner calibration for square boards shown with perspective. */
public class BoardCalibrationActivity extends Activity {
    private static final String[] CORNER_NAMES = {
            "الزاوية العلوية اليسرى",
            "الزاوية العلوية اليمنى",
            "الزاوية السفلية اليمنى",
            "الزاوية السفلية اليسرى"
    };

    private FrameLayout root;
    private LinearLayout instructions;
    private boolean calibrationStarted;
    private boolean whiteAtBottom = true;
    private final float[] corners = new float[8];
    private int cornerCount;
    private int screenWidth, screenHeight;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setBackgroundDrawable(new ColorDrawable(0x33000000));

        DisplayMetrics metrics = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
        screenWidth = metrics.widthPixels;
        screenHeight = metrics.heightPixels;

        root = new FrameLayout(this);
        root.setOnTouchListener((view, event) -> handleCalibrationTouch(event));
        instructions = new LinearLayout(this);
        instructions.setOrientation(LinearLayout.VERTICAL);
        instructions.setPadding(18, 14, 18, 14);
        instructions.setBackgroundColor(0xEE172033);
        instructions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView title = new TextView(this);
        title.setText("معايرة منظور رقعة الشطرنج");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18);
        instructions.addView(title);

        Button orientation = new Button(this);
        orientation.setText("اتجاه القطع: الأبيض في الأسفل");
        orientation.setOnClickListener(v -> {
            whiteAtBottom = !whiteAtBottom;
            orientation.setText(whiteAtBottom
                    ? "اتجاه القطع: الأبيض في الأسفل"
                    : "اتجاه القطع: الأسود في الأسفل");
        });
        instructions.addView(orientation);

        TextView message = new TextView(this);
        message.setText("اترك اللعبة ظاهرة خلف هذه النافذة. سنحدد زوايا الرقعة الأربع بالترتيب، وليس مجرد مستطيل.");
        message.setTextColor(Color.WHITE);
        message.setPadding(0, 8, 0, 8);
        instructions.addView(message);

        Button start = new Button(this);
        start.setText("ابدأ تحديد الزوايا الأربع");
        start.setOnClickListener(v -> {
            cornerCount = 0;
            calibrationStarted = true;
            instructions.setVisibility(View.GONE);
            promptNextCorner();
        });
        instructions.addView(start);

        Button cancel = new Button(this);
        cancel.setText("إلغاء");
        cancel.setOnClickListener(v -> finish());
        instructions.addView(cancel);

        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP);
        root.addView(instructions, panelParams);
        setContentView(root);
    }

    private boolean handleCalibrationTouch(MotionEvent event) {
        if (!calibrationStarted || event.getAction() != MotionEvent.ACTION_DOWN) return false;
        float x = event.getRawX();
        float y = event.getRawY();
        if (x < 0 || y < 0 || x >= screenWidth || y >= screenHeight) return true;

        corners[cornerCount * 2] = x;
        corners[cornerCount * 2 + 1] = y;
        cornerCount++;

        if (cornerCount < 4) {
            promptNextCorner();
            return true;
        }

        boolean saved = BoardGeometry.saveQuadrilateral(
                this, corners, screenWidth, screenHeight, whiteAtBottom);
        if (saved) {
            Toast.makeText(this, "تم حفظ منظور الرقعة. ستُستخدم الزوايا نفسها للرؤية واللمس.", Toast.LENGTH_LONG).show();
            setResult(RESULT_OK);
            finish();
        } else {
            cornerCount = 0;
            Toast.makeText(this, "الزوايا غير صالحة أو متقاطعة. أعد تحديدها بالترتيب حول الرقعة.", Toast.LENGTH_LONG).show();
            promptNextCorner();
        }
        return true;
    }

    private void promptNextCorner() {
        if (cornerCount < 4) {
            Toast.makeText(this, "المس " + CORNER_NAMES[cornerCount], Toast.LENGTH_LONG).show();
        }
    }
}
