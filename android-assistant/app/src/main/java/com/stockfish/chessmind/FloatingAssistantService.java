package com.stockfish.chessmind;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingAssistantService extends Service {
    private WindowManager windowManager;
    private View panel;

    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        showPanel();
    }

    private void showPanel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(10, 10, 10, 10);
        box.setBackgroundColor(0xEE172033);

        TextView header = new TextView(this);
        header.setText("♟ مساعد الشطرنج  ⋮");
        header.setTextColor(0xFFFFFFFF);
        header.setTextSize(16);
        header.setPadding(8, 8, 8, 12);
        box.addView(header);

        Button capture = button("السماح بقراءة الشاشة");
        capture.setOnClickListener(v -> {
            Intent intent = new Intent(this, ScreenCaptureActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        });
        box.addView(capture);

        Button analyze = button("تحليل الرقعة");
        analyze.setOnClickListener(v -> setStatus("سيتم تفعيل تحليل الرقعة في المرحلة التالية."));
        box.addView(analyze);

        Button play = button("العب بدلاً مني");
        play.setOnClickListener(v -> setStatus("لم يتم تشغيل اللعب التلقائي بعد. نحتاج أولاً إلى التعرف على الرقعة."));
        box.addView(play);

        Button pause = button("إيقاف");
        pause.setOnClickListener(v -> setStatus("تم إيقاف أوامر المساعد."));
        box.addView(pause);

        Button close = button("إخفاء الواجهة");
        close.setOnClickListener(v -> stopSelf());
        box.addView(close);

        panel = box;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = 12;
        params.y = 180;
        windowManager.addView(panel, params);

        header.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = params.x; startY = params.y;
                    touchX = e.getRawX(); touchY = e.getRawY(); return true;
                }
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    params.x = startX + (int)(e.getRawX() - touchX);
                    params.y = startY + (int)(e.getRawY() - touchY);
                    windowManager.updateViewLayout(panel, params); return true;
                }
                return e.getAction() == MotionEvent.ACTION_UP;
            }
        });
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        return b;
    }

    private void setStatus(String message) {
        if (panel instanceof LinearLayout) {
            TextView status = new TextView(this);
            status.setText(message);
            status.setTextColor(0xFFFFFFFF);
            status.setPadding(8, 8, 8, 8);
            ((LinearLayout) panel).addView(status, 1);
        }
    }

    @Override public void onDestroy() {
        if (panel != null && windowManager != null) windowManager.removeView(panel);
        panel = null;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
