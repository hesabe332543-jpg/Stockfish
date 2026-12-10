package com.stockfish.chessmind;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import android.os.Build;
import android.widget.Toast;

public class ScreenCaptureActivity extends Activity {
    private static final int REQUEST_CAPTURE = 501;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        MediaProjectionManager manager = (MediaProjectionManager)
                getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_CAPTURE);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CAPTURE && resultCode == RESULT_OK && data != null) {
            Intent service = new Intent(this, ScreenCaptureService.class);
            service.putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode);
            service.putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service);
            else startService(service);
            Toast.makeText(this,
                    "تم السماح بالتقاط الشاشة. تمييز القطع إضافة اختيارية لم تجهز بعد.",
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, "لم يتم السماح بالتقاط الشاشة", Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
