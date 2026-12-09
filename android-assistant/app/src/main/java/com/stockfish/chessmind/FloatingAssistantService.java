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

/** Movable Arabic overlay with collapse/expand and compact/full modes. */
public class FloatingAssistantService extends Service {
    private WindowManager wm;
    private WindowManager.LayoutParams params;
    private View currentView;
    private boolean expanded = true;
    private boolean compact = false;
    private String level = "متوسط";

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager)getSystemService(WINDOW_SERVICE);
        showPanel();
    }

    private WindowManager.LayoutParams makeParams() {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = 12; p.y = 180;
        return p;
    }

    private void showPanel() {
        params = makeParams();
        render();
    }

    private void render() {
        if (currentView != null) {
            try { wm.removeView(currentView); } catch (Exception ignored) {}
        }
        if (!expanded) {
            TextView bubble = new TextView(this);
            bubble.setText("♟");
            bubble.setTextSize(25);
            bubble.setTextColor(0xFFFFFFFF);
            bubble.setGravity(Gravity.CENTER);
            bubble.setBackgroundColor(0xEE1769AA);
            bubble.setPadding(18, 12, 18, 12);
            bubble.setOnClickListener(v -> { expanded = true; render(); });
            currentView = bubble;
        } else {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(8, 8, 8, 8);
            box.setBackgroundColor(0xEE172033);
            box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            int width = compact ? dp(165) : dp(235);
            box.setLayoutParams(new LinearLayout.LayoutParams(width, -2));

            TextView header = new TextView(this);
            header.setText("♟ مساعد الشطرنج   ⠿");
            header.setTextColor(0xFFFFFFFF);
            header.setTextSize(16);
            header.setPadding(8, 10, 8, 10);
            box.addView(header);
            header.setOnTouchListener(new View.OnTouchListener() {
                int sx, sy; float tx, ty;
                @Override public boolean onTouch(View v, MotionEvent e) {
                    if (e.getAction() == MotionEvent.ACTION_DOWN) {
                        sx=params.x; sy=params.y; tx=e.getRawX(); ty=e.getRawY(); return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        params.x=sx+(int)(e.getRawX()-tx);
                        params.y=sy+(int)(e.getRawY()-ty);
                        try { wm.updateViewLayout(currentView,params); } catch(Exception ignored) {}
                        return true;
                    }
                    return e.getAction()==MotionEvent.ACTION_UP;
                }
            });

            add(box, "تحليل الرقعة", () -> status("قراءة الرقعة لم تكتمل بعد؛ لن ننفذ نقلة قبل التأكد من الوضعية."));
            if (!compact) {
                add(box, "قوة العقل: خفيف", () -> chooseLevel("خفيف"));
                add(box, "قوة العقل: متوسط", () -> chooseLevel("متوسط"));
                add(box, "قوة العقل: قوي", () -> chooseLevel("قوي"));
                add(box, "العب بدلاً مني", () -> status("اللعب التلقائي ينتظر اكتمال قراءة الرقعة وربط ملف Stockfish."));
                add(box, "إيقاف اللعب", () -> status("تم طلب إيقاف المساعد."));
                add(box, "السماح بقراءة الشاشة", () -> {
                    Intent i=new Intent(this,ScreenCaptureActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i);
                });
            }
            add(box, compact ? "تكبير الواجهة" : "تصغير الواجهة", () -> { compact=!compact; render(); });
            add(box, "إخفاء إلى فقاعة", () -> { expanded=false; render(); });
            add(box, "إغلاق المساعد", this::stopSelf);
            TextView state = new TextView(this);
            state.setText("مستوى التفكير: "+level);
            state.setTextColor(0xFFFFFFFF);
            state.setPadding(8,6,8,6);
            box.addView(state, 1);
            currentView = box;
        }
        if (currentView.getParent()==null) wm.addView(currentView,params);
    }

    private void chooseLevel(String value) {
        level=value;
        // Applied to Stockfish when the native engine is packaged and started.
        status("تم اختيار مستوى "+value+". سيطبق على المحرك عند اكتمال دمجه.");
        render();
    }

    private void add(LinearLayout box, String label, Runnable action) {
        Button b=new Button(this);
        b.setText(label);
        b.setTextSize(12);
        b.setOnClickListener(v -> action.run());
        box.addView(b,new LinearLayout.LayoutParams(-1,-2));
    }

    private void status(String message) {
        android.widget.Toast.makeText(this,message,android.widget.Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return (int)(value*getResources().getDisplayMetrics().density+0.5f);
    }

    @Override public void onDestroy() {
        if(currentView!=null) try { wm.removeView(currentView); } catch(Exception ignored) {}
        currentView=null;
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
