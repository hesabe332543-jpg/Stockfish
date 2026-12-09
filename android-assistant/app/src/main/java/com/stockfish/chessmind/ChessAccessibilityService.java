package com.stockfish.chessmind;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.view.accessibility.AccessibilityEvent;
import android.graphics.Path;
import android.os.Build;

public class ChessAccessibilityService extends AccessibilityService {
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // Screen interpretation and chess-square targeting will be added after
        // supported game layouts are measured and validated.
    }

    @Override public void onInterrupt() { }

    public void tap(float x, float y) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Path path = new Path();
            path.moveTo(x, y);
            dispatchGesture(new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(path, 0, 80))
                    .build(), null, null);
        }
    }
}
