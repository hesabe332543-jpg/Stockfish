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

/** Arabic floating controller and guarded one-side automatic chess player. */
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
    private volatile String playerSide = "w";
    private volatile boolean dragMoves;
    private volatile boolean autoPlay;
    private volatile boolean analysisRunning;
    private Thread playThread;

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
                addButton(panel, "ألعب بالأبيض", () -> setPlayerSide("w"));
                addButton(panel, "ألعب بالأسود", () -> setPlayerSide("b"));
                addButton(panel, "قوة العقل: خفيف", () -> setStrength(StockfishEngine.Strength.LIGHT));
                addButton(panel, "قوة العقل: متوسط", () -> setStrength(StockfishEngine.Strength.MEDIUM));
                addButton(panel, "قوة العقل: قوي", () -> setStrength(StockfishEngine.Strength.STRONG));
                addButton(panel, dragMoves ? "طريقة الحركة: سحب" : "طريقة الحركة: ضغطتان",
                        this::toggleMoveMethod);
                addButton(panel, "معايرة زوايا الرقعة الأربع", this::calibrateBoard);
                addButton(panel, "فحص إطار الرؤية", this::inspectVisionFrame);
                addButton(panel, "العب بدلاً مني", this::startAutomaticPlay);
                addButton(panel, "إيقاف التفكير واللعب", this::stopThinkingAndCapture);
                addButton(panel, "السماح بالتقاط شاشة اللعبة", this::requestScreenCapture);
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
                ? "وضعية اللعبة: مقروءة" : "وضعية اللعبة: غير معروفة";
        String calibration = BoardGeometry.isCalibrated(this)
                ? "إحداثيات الرقعة: جاهزة" : "إحداثيات الرقعة: تحتاج معايرة";
        String engineState = engine != null && engine.isRunning()
                ? "عقل Stockfish: يعمل" : "عقل Stockfish: لم يبدأ";
        BoardFrameAnalyzer.Snapshot visual = BoardVision.getVisualSnapshot();
        String samples = visual == null ? "عينات الصورة: لا توجد"
                : "عينات الصورة: " + visual.getSquareCount() + "/64";
        RecognizedBoard recognized = BoardVision.getRecognizedBoard();
        String classifier;
        if (!BoardVision.isClassifierAvailable()) {
            classifier = BoardVision.getClassifierStatus();
        } else if (recognized != null) {
            classifier = "الرؤية: 64 مربعاً، الثقة " + Math.round(recognized.meanConfidence * 100) + "%";
        } else {
            classifier = "الرؤية: النموذج يعمل وينتظر وضعية مؤكدة";
        }
        return accessibility + "\n" + board + "\n" + calibration
                + "\n" + engineState + "\n" + samples + "\n" + classifier
                + "\nطريقة الحركة: " + (dragMoves ? "سحب" : "ضغطتان")
                + "\nلونك: " + ("w".equals(playerSide) ? "الأبيض" : "الأسود")
                + "  |  العقل: " + strength.arabicName;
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

    private void setPlayerSide(String side) {
        playerSide = side;
        showStatus("تم اختيار اللعب باللون " + ("w".equals(side) ? "الأبيض" : "الأسود"));
        if (expanded) render();
    }

    private void toggleMoveMethod() {
        dragMoves = !dragMoves;
        showStatus("طريقة التنفيذ: " + (dragMoves ? "سحب القطعة" : "الضغط على المربعين"));
        if (expanded) render();
    }

    private void setStrength(StockfishEngine.Strength value) {
        strength = value;
        if (engine != null && engine.isRunning()) {
            try {
                // setStrength waits for the current UCI search to finish; do not
                // abort a move that the automatic player is already about to play.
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
        if (autoPlay) {
            showStatus("أوقف اللعب التلقائي قبل بدء تحليل منفصل.");
            return;
        }
        String fen = BoardVision.getCurrentFen();
        if (fen == null) {
            showStatus("اللعبة لم تكشف وضعية الرقعة لخدمة إمكانية الوصول. لم أخمّن القطع.");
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
                if (!analysisRunning) return;
                if (!BoardVision.waitForVisualConfirmation(fen, 7000)) {
                    throw new IOException("لم تتطابق صورة الرقعة مع وضعية اللعبة؛ لم يبدأ التحليل.");
                }
                if (!engine.isRunning()) engine.start(getApplicationContext());
                if (!analysisRunning) {
                    engine.close();
                    return;
                }
                engine.setStrength(strength);
                String move = engine.bestMove(fen);
                if (move == null || !move.matches("[a-h][1-8][a-h][1-8][qrbn]?")) {
                    showStatus("أعاد العقل نقلة غير مفهومة؛ لم أرسل أي لمس.");
                    return;
                }
                showStatus("أفضل نقلة حسب Stockfish: " + move.substring(0, 2)
                        + " إلى " + move.substring(2, 4));
            } catch (Exception error) {
                showStatus("تعذر التحليل: " + error.getMessage());
            } finally {
                analysisRunning = false;
            }
        }, "ChessMind-Analysis").start();
    }

    private void inspectVisionFrame() {
        BoardFrameAnalyzer.Snapshot snapshot = BoardVision.getVisualSnapshot();
        if (snapshot == null) {
            if (BoardVision.getLastFrameAt() == 0) {
                showStatus("لم تصل صورة شاشة بعد. اسمح بالتقاط الشاشة أولاً ثم اعرض لعبة الشطرنج.");
            } else if (!BoardGeometry.isCalibrated(this)) {
                showStatus("وصلت صورة الشاشة، لكن عاير زوايا الرقعة الأربع أولاً.");
            } else {
                showStatus("لم تكتمل عينة الصورة. أعد تشغيل التقاط الشاشة وتأكد من ظهور الرقعة.");
            }
            return;
        }

        RecognizedBoard recognized = BoardVision.getRecognizedBoard();
        if (!BoardVision.isClassifierAvailable()) {
            showStatus("تم فحص مظهر المربعات الـ64، لكن " + BoardVision.getClassifierStatus()
                    + " لا أستطيع تسمية القطع تلقائياً قبل إضافة نموذج مدرّب.");
        } else if (recognized == null) {
            showStatus("النموذج لم يتمكن من تأكيد جميع القطع بثقة كافية. لن أخمّن ولن أنفذ لمسات.");
        } else if (BoardVision.isCurrentFenVisuallyConfirmed()) {
            showStatus("تم التعرف على القطع الـ64، والصورة تطابق وضعية اللعبة. الثقة المتوسطة "
                    + Math.round(recognized.meanConfidence * 100) + "%.");
        } else {
            showStatus("تم التعرف على القطع، لكن الوضعية لا تطابق بيانات اللعبة. أوقفت التحليل واللمس.");
        }
    }

    private void calibrateBoard() {
        Intent intent = new Intent(this, BoardCalibrationActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private void startAutomaticPlay() {
        if (analysisRunning) {
            showStatus("انتظر انتهاء التحليل قبل بدء اللعب التلقائي.");
            return;
        }
        if (autoPlay) {
            showStatus("اللعب التلقائي يعمل بالفعل.");
            return;
        }
        if (!ChessAccessibilityService.isEnabledForThisApp()) {
            showStatus("فعّل خدمة إمكانية الوصول أولاً.");
            return;
        }
        if (!BoardGeometry.isCalibrated(this)) {
            showStatus("عاير حدود الرقعة أولاً من زر معايرة حدود الرقعة.");
            return;
        }
        if (BoardVision.getCurrentFen() == null) {
            showStatus("لا توجد وضعية FEN حديثة من اللعبة؛ لن أبدأ الضغط.");
            return;
        }
        autoPlay = true;
        playThread = new Thread(this::runAutomaticPlay, "ChessMind-AutoPlay");
        playThread.start();
        showStatus("بدأ المساعد. سيلعب فقط في دور اللون الذي اخترته.");
    }

    private void runAutomaticPlay() {
        boolean endedNormally = false;
        try {
            if (!autoPlay) return;
            if (!engine.isRunning()) engine.start(getApplicationContext());
            if (!autoPlay) {
                engine.close();
                return;
            }
            engine.setStrength(strength);

            while (autoPlay && !Thread.currentThread().isInterrupted()) {
                String fen = BoardVision.getCurrentFen();
                if (fen == null) {
                    showStatus("أنتظر ظهور وضعية الرقعة في معلومات اللعبة...");
                    break;
                }

                String[] fields = fen.trim().split("\\s+");
                if (fields.length < 2) {
                    showStatus("صيغة وضعية الرقعة غير مكتملة. أوقفت اللعب.");
                    break;
                }

                if (!playerSide.equals(fields[1])) {
                    showStatus("أنتظر دور " + ("w".equals(playerSide) ? "الأبيض" : "الأسود") + "...");
                    String next = BoardVision.waitForDifferentFen(fen, 45000);
                    if (next == null) {
                        showStatus("لم تتغير وضعية اللعبة خلال الانتظار؛ أوقفت اللعب بأمان.");
                        break;
                    }
                    continue;
                }

                if (!BoardVision.waitForVisualConfirmation(fen, 8000)) {
                    showStatus("لم تتأكد الرؤية من القطع الـ64؛ لن ألمس الشاشة.");
                    break;
                }
                String move = engine.bestMove(fen);
                if (!autoPlay) break;
                String latestFen = BoardVision.getCurrentFen();
                if (latestFen == null || !latestFen.equals(fen)) {
                    showStatus("تغيّرت وضعية اللعبة أثناء التفكير؛ ألغيت النقلة لتجنب الضغط على حركة قديمة.");
                    break;
                }
                if (!BoardVision.isCurrentFenVisuallyConfirmed()) {
                    showStatus("لم تعد صورة الرقعة مؤكدة بعد التفكير؛ ألغيت اللمس.");
                    break;
                }
                if (move == null || !move.matches("[a-h][1-8][a-h][1-8][qrbn]?")) {
                    showStatus("أعاد العقل نقلة غير مفهومة. أوقفت التنفيذ.");
                    break;
                }
                UciMoveGuard.Result moveCheck = UciMoveGuard.validate(fen, move, playerSide);
                if (!moveCheck.allowed) {
                    showStatus("رفضت تنفيذ النقلة لحماية اللعب: " + moveCheck.reason);
                    break;
                }
                String expectedFen = FenMoveApplier.apply(fen, move);
                if (expectedFen == null) {
                    showStatus("لم أستطع حساب الوضعية المتوقعة بعد النقلة؛ أوقفت اللمس للحماية.");
                    break;
                }
                if (move.length() == 5) {
                    showStatus("هذه نقلة ترقية؛ اختر قطعة الترقية يدوياً ثم أعد التشغيل.");
                    break;
                }

                float[] from = BoardGeometry.centerForSquare(this, move.substring(0, 2));
                float[] to = BoardGeometry.centerForSquare(this, move.substring(2, 4));
                if (from == null || to == null) {
                    showStatus("معايرة الرقعة غير صالحة لهذه الشاشة.");
                    break;
                }
                if (dragMoves) {
                    if (!ChessAccessibilityService.dragAndWait(
                            from[0], from[1], to[0], to[1], 450, 4000)) {
                        showStatus("تعذر سحب القطعة. تحقق من إمكانية الوصول أو جرّب طريقة الضغطتين.");
                        break;
                    }
                } else {
                    if (!ChessAccessibilityService.tapAndWait(from[0], from[1], 3000)) {
                        showStatus("تعذر الضغط على مربع البداية. تحقق من إمكانية الوصول.");
                        break;
                    }
                    Thread.sleep(180);
                    if (!autoPlay) break;
                    if (!ChessAccessibilityService.tapAndWait(to[0], to[1], 3000)) {
                        showStatus("تعذر الضغط على مربع الوصول. أوقفت اللعب.");
                        break;
                    }
                }

                showStatus("نفذت النقلة " + move + ". أنتظر تحديث اللعبة...");
                String nextFen = BoardVision.waitForDifferentFen(fen, 12000);
                if (nextFen == null) {
                    showStatus("لم تؤكد اللعبة تغير الوضعية بعد الضغط؛ أوقفت اللعب لتجنب نقلة خاطئة.");
                    break;
                }
                if (!FenMoveApplier.samePosition(expectedFen, nextFen)) {
                    showStatus("تغيرت اللعبة لكن وضعيتها لا تطابق نقلة Stockfish؛ أوقفت اللعب ولم أواصل.");
                    break;
                }
                showStatus("تم تأكيد النقلة من وضعية اللعبة الجديدة.");
            }
            endedNormally = true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Exception error) {
            showStatus("توقف اللعب: " + error.getMessage());
        } finally {
            autoPlay = false;
            if (endedNormally) showStatus("توقف التشغيل التلقائي.");
        }
    }

    private void stopThinkingAndCapture() {
        autoPlay = false;
        if (playThread != null) playThread.interrupt();
        if (engine != null) {
            engine.stopSearch();
            engine.close();
        }
        stopService(new Intent(this, ScreenCaptureService.class));
        BoardVision.clearPosition();
        BoardVision.clearVisualSnapshot();
        analysisRunning = false;
        showStatus("تم إيقاف التفكير واللعب والتقاط الشاشة.");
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
        autoPlay = false;
        if (playThread != null) playThread.interrupt();
        stopService(new Intent(this, ScreenCaptureService.class));
        BoardVision.clearPosition();
        BoardVision.clearVisualSnapshot();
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
