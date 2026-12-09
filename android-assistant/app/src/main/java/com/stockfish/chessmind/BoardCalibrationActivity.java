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

/** Lets the user mark the visible board corners while the game remains behind the translucent screen. */
public class BoardCalibrationActivity extends Activity {
    private FrameLayout root;
    private LinearLayout instructions;
    private TextView message;
    private boolean calibrationStarted;
    private boolean whiteAtBottom = true;
    private float firstX, firstY;
    private int screenWidth, screenHeight;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setBackgroundDrawable(new ColorDrawable(0x33000000));
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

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
        title.setText("معايرة رقعة الشطرنج");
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

        message = new TextView(this);
        message.setText("اترك اللعبة ظاهرة خلف هذه النافذة، ثم ابدأ المعايرة.");
        message.setTextColor(Color.WHITE);
        message.setPadding(0, 8, 0, 8);
        instructions.addView(message);

        Button start = new Button(this);
        start.setText("ابدأ تحديد حدود الرقعة");
        start.setOnClickListener(v -> {
            calibrationStarted = true;
            instructions.setVisibility(View.GONE);
            Toast.makeText(this, "المس الزاوية العلوية اليسرى للرقعة", Toast.LENGTH_LONG).show();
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
        if (firstX == 0 && firstY == 0) {
            firstX = x;
            firstY = y;
            Toast.makeText(this, "حسناً. المس الآن الزاوية السفلية اليمنى للرقعة.", Toast.LENGTH_LONG).show();
            return true;
        }
        boolean saved = BoardGeometry.save(this, firstX, firstY, x, y,
                screenWidth, screenHeight, whiteAtBottom);
        if (saved) {
            Toast.makeText(this, "تم حفظ حدود الرقعة بنجاح.", Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        } else {
            firstX = 0;
            firstY = 0;
            Toast.makeText(this, "الحدود ليست مربعة أو خارج الشاشة. أعد تحديد الزاويتين.", Toast.LENGTH_LONG).show();
        }
        return true;
    }


}
