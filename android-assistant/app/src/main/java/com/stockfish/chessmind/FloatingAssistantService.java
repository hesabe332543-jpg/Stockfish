package com.stockfish.chessmind;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;

/** Movable Arabic overlay: expand, collapse to bubble, resize, analyse and stop. */
public class FloatingAssistantService extends Service {
    private static final String CHANNEL_ID = "chess_assistant_overlay";
    private static final int NOTIFICATION_ID = 4200;

    private WindowManager windowManager;
    private WindowManager.LayoutParams params;
    private View currentView;
    private TextView statusView;
    private boolean expanded = true;
    private boolean compact = false;
    private StockfishEngine engine;
    private StockfishEngine.Strength strength = StockfishEngine.Strength.MEDIUM;
    private volatile boolean analysisRunning;

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        startForeground(NOTIFICATION_ID, builder
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setContentTitle("مساعد الشطرنج")
                .setContentText("النافذة العائمة جاهزة")
                .setOngoing(true)
                .build());

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        engine = new StockfishEngine();
        params = createWindowParams();
        render();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "مساعد الشطرنج", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE))
                    .createNotificationChannel(channel);
        }
    }

    private WindowManager.LayoutParams createWindowParams() {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = 14;
        p.y = 190;
        return p;
    }

    private void render() {
        if (currentView != null) {
            try { windowManager.removeView(currentView); } catch (Exception ignored) { }
        }
        statusView = null;

        if (!expanded) {
            TextView bubble = new TextView(this);
            bubble.setText("♟");
            bubble.setTextSize(25);
            bubble.setTextColor(0xFFFFFFFF);
            bubble.setGravity(Gravity.CENTER);
            bubble.setBackgroundColor(0xEE1769AA);
            bubble.setPadding(18, 12, 18, 12);
            bubble.setElevation(dp(8));
            installBubbleTouch(bubble);
            currentView = bubble;
        } else {
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(dp(8), dp(8), dp(8), dp(8));
            panel.setBackgroundColor(0xF0182235);
            panel.setElevation(dp(8));
            panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            int width = compact ? dp(170) : dp(245);
            panel.setLayoutParams(new LinearLayout.LayoutParams(width, -2));

            TextView header = new TextView(this);
            header.setText("♟  مساعد الشطرنج     ⠿");
            header.setTextColor(0xFFFFFFFF);
            header.setTextSize(16);
            header.setPadding(dp(10), dp(12), dp(10), dp(12));
            panel.addView(header);
            installHeaderDrag(header);

            statusView = new TextView(this);
            statusView.setText(statusText());
            statusView.setTextColor(0xFFDAE7F5);
            statusView.setTextSize(12);
            statusView.setPadding(dp(8), dp(5), dp(8), dp(7));
            panel.addView(statusView);

            addButton(panel, "تحليل الرقعة", this::analyseCurrentPosition);
            if (!compact) {
                addButton(panel, "قوة العقل: خفيف", () -> setStrength(StockfishEngine.Strength.LIGHT));
                addButton(panel, "قوة العقل: متوسط", () -> setStrength(StockfishEngine.Strength.MEDIUM));
                addButton(panel, "قوة العقل: قوي", () -> setStrength(StockfishEngine.Strength.STRONG));
                addButton(panel, "العب بدلاً مني", this::startAutomaticPlay);
                addButton(panel, "إيقاف التفكير واللعب", this::stopThinkingAndCapture);
                addButton(panel, "السماح بقراءة شاشة اللعبة", this::requestScreenCapture);
                addButton(panel, "إعدادات إمكانية الوصول", () ->
                        startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
            }
            addButton(panel, compact ? "تكبير الواجهة" : "تصغير الواجهة", () -> {
                compact = !compact;
                render();
            });
            addButton(panel, "إخفاء إلى فقاعة", () -> {
                expanded = false;
                render();
            });
            addButton(panel, "إغلاق المساعد", this::stopSelf);
            currentView = panel;
        }

        if (currentView.getParent() == null) {
            try {
                windowManager.addView(currentView, params);
            } catch (SecurityException error) {
                stopSelf();
            } catch (Exception error) {
                stopSelf();
            }
        }
    }

    private String statusText() {
        String accessibility = ChessAccessibilityService.isEnabledForThisApp()
                ? "إمكانية الوصول: مفعّلة" : "إمكانية الوصول: غير مفعّلة";
        String board = BoardVision.isBoardPositionVerified()
                ? "وضعية الرقعة: مقروءة" : "وضعية الرقعة: غير معروفة";
        return accessibility + "\n" + board + "\nالعقل: " + strength.arabicName;
    }

    private void addButton(LinearLayout panel, String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(12);
        button.setAllCaps(false);
        button.setOnClickListener(v -> action.run());
        panel.addView(button, new LinearLayout.LayoutParams(-1, -2));
    }

    private void installHeaderDrag(View header) {
        header.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;
            private boolean moved;

            @Override public boolean onTouch(View view, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = params.x;
                    startY = params.y;
                    touchX = event.getRawX();
                    touchY = event.getRawY();
                    moved = false;
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    int dx = (int) (event.getRawX() - touchX);
                    int dy = (int) (event.getRawY() - touchY);
                    if (Math.abs(dx) + Math.abs(dy) > dp(4)) moved = true;
                    params.x = startX + dx;
                    params.y = startY + dy;
                    try { windowManager.updateViewLayout(currentView, params); }
                    catch (Exception ignored) { }
                    return true;
                }
                return event.getAction() == MotionEvent.ACTION_UP || moved;
            }
        });
    }

    private void installBubbleTouch(View bubble) {
        bubble.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;
            private boolean moved;

            @Override public boolean onTouch(View view, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = params.x;
                    startY = params.y;
                    touchX = event.getRawX();
                    touchY = event.getRawY();
                    moved = false;
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    int dx = (int) (event.getRawX() - touchX);
                    int dy = (int) (event.getRawY() - touchY);
                    if (Math.abs(dx) + Math.abs(dy) > dp(6)) moved = true;
                    params.x = startX + dx;
                    params.y = startY + dy;
                    try { windowManager.updateViewLayout(currentView, params); }
                    catch (Exception ignored) { }
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    if (!moved) {
                        expanded = true;
                        render();
                    }
                    return true;
                }
                return true;
            }
        });
    }

    private void setStrength(StockfishEngine.Strength value) {
        strength = value;
        if (engine != null && engine.isRunning()) {
            engine.stopSearch();
            try {
                engine.setStrength(strength);
                showStatus("تم تغيير قوة العقل إلى " + strength.arabicName);
            } catch (IOException error) {
                showStatus("تعذر تغيير القوة: " + error.getMessage());
            }
        } else {
            showStatus("تم اختيار مستوى " + strength.arabicName + " وسيُطبّق عند تشغيل العقل.");
        }
        if (expanded) render();
    }

    private void analyseCurrentPosition() {
        String fen = BoardVision.getCurrentFen();
        if (fen == null) {
            showStatus("لم أستطع قراءة وضعية الشطرنج من معلومات اللعبة. لن أخمّن أماكن القطع أو أرسل ضغطات.");
            return;
        }
        if (analysisRunning) {
            showStatus("العقل يحلل بالفعل.");
            return;
        }
        analysisRunning = true;
        showStatus("جارٍ تشغيل عقل Stockfish وتحليل الوضعية...");
        new Thread(() -> {
            try {
                if (!engine.isRunning()) engine.start(getApplicationContext());
                engine.setStrength(strength);
                String move = engine.bestMove(fen);
                showStatus("أفضل نقلة وجدها العقل: " + move);
            } catch (Exception error) {
                showStatus("تعذر التحليل: " + error.getMessage());
            } finally {
                analysisRunning = false;
            }
        }, "ChessMind-Analysis").start();
    }

    private void startAutomaticPlay() {
        String fen = BoardVision.getCurrentFen();
        if (fen == null) {
            showStatus("اللعب التلقائي متوقف بأمان: هذه اللعبة لم تكشف وضعية الرقعة بعد.");
            return;
        }
        if (!ChessAccessibilityService.isEnabledForThisApp()) {
            showStatus("فعّل خدمة إمكانية الوصول أولاً. لم يتم إرسال أي ضغطات.");
            return;
        }
        showStatus("تم التعرف على FEN، لكن تحديد إحداثيات مربعات هذه اللعبة لم يُعاير بعد؛ لن أنفذ نقلة عشوائية.");
    }

    private void stopThinkingAndCapture() {
        if (engine != null) {
            engine.stopSearch();
            engine.close();
        }
        Intent stopCapture = new Intent(this, ScreenCaptureService.class);
        stopCapture.setAction(ScreenCaptureService.ACTION_STOP);
        startService(stopCapture);
        BoardVision.clearPosition();
        analysisRunning = false;
        showStatus("تم إيقاف التفكير والتقاط الشاشة.");
    }

    private void requestScreenCapture() {
        Intent intent = new Intent(this, ScreenCaptureActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private void showStatus(String message) {
        android.os.Handler main = new android.os.Handler(getMainLooper());
        main.post(() -> {
            if (statusView != null) statusView.setText(message);
            android.widget.Toast.makeText(getApplicationContext(), message,
                    android.widget.Toast.LENGTH_LONG).show();
        });
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override public void onDestroy() {
        if (engine != null) engine.close();
        if (currentView != null) {
            try { windowManager.removeView(currentView); } catch (Exception ignored) { }
        }
        currentView = null;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }
}
