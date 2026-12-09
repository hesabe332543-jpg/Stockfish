package com.stockfish.chessmind;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {
    private static final int REQUEST_OVERLAY=410;
    @Override protected void onCreate(Bundle state){super.onCreate(state);showHome();}
    private void showHome(){
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(24,32,24,24);
        root.setGravity(Gravity.CENTER_HORIZONTAL); root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        TextView title=new TextView(this); title.setText("مساعد الشطرنج"); title.setTextSize(26); title.setGravity(Gravity.CENTER);
        root.addView(title,new LinearLayout.LayoutParams(-1,-2));
        TextView info=new TextView(this);
        info.setText("مساعد عائم لألعاب الشطرنج دون إنترنت.\nالتقاط الشاشة لا يبدأ إلا بعد موافقتك من نافذة أندرويد.");
        info.setTextSize(17); info.setPadding(0,22,0,22); root.addView(info);
        Button overlay=new Button(this); overlay.setText("السماح بالظهور فوق التطبيقات");
        overlay.setOnClickListener(v->requestOverlay()); root.addView(overlay,new LinearLayout.LayoutParams(-1,-2));
        Button access=new Button(this); access.setText("فتح إعدادات إمكانية الوصول");
        access.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(access,new LinearLayout.LayoutParams(-1,-2));
        Button capture=new Button(this); capture.setText("السماح بقراءة شاشة اللعبة");
        capture.setOnClickListener(v->startActivity(new Intent(this,ScreenCaptureActivity.class)));
        root.addView(capture,new LinearLayout.LayoutParams(-1,-2));
        Button start=new Button(this); start.setText("إظهار الواجهة العائمة");
        start.setOnClickListener(v->{if(Settings.canDrawOverlays(this))startOverlay();else requestOverlay();});
        root.addView(start,new LinearLayout.LayoutParams(-1,-2)); setContentView(root);
    }
    private void requestOverlay(){
        if(!Settings.canDrawOverlays(this)){
            Intent i=new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName()));
            startActivityForResult(i,REQUEST_OVERLAY);
        } else startOverlay();
    }
    private void startOverlay(){startService(new Intent(this,FloatingAssistantService.class));finish();}
}
