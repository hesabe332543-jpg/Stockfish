package com.stockfish.chessmind;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * User-enabled input service. It reads accessibility labels when available
 * and can issue taps only after an explicit app action requests them.
 */
public class ChessAccessibilityService extends AccessibilityService {
    private static volatile ChessAccessibilityService activeService;

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        activeService = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null) return;
            StringBuilder accessibleText = new StringBuilder(2048);
            int[] visited = new int[] {0};
            collectText(root, accessibleText, visited);
            if (accessibleText.length() > 0) {
                BoardVision.onAccessibilityText(accessibleText);
            }
        } catch (Exception ignored) {
            // Games can change their accessibility tree while an event is read.
        } finally {
            if (root != null) root.recycle();
        }
    }

    private void collectText(AccessibilityNodeInfo node, StringBuilder out, int[] visited) {
        if (node == null || visited[0] >= 600 || out.length() >= 12000) return;
        visited[0]++;
        CharSequence text = node.getText();
        CharSequence description = node.getContentDescription();
        if (text != null) out.append(text).append(' ');
        if (description != null) out.append(description).append(' ');

        int childCount = Math.min(node.getChildCount(), 100);
        for (int i = 0; i < childCount && visited[0] < 600 && out.length() < 12000; i++) {
            AccessibilityNodeInfo child = null;
            try {
                child = node.getChild(i);
                if (child != null) collectText(child, out, visited);
            } catch (Exception ignored) {
            } finally {
                if (child != null) child.recycle();
            }
        }
    }

    @Override public void onInterrupt() {
        // Android may interrupt the service while changing system UI.
    }

    /** Sends one tap through Android Accessibility; returns false if not enabled. */
    public static boolean tap(float x, float y) {
        ChessAccessibilityService service = activeService;
        if (service == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false;
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 90))
                .build();
        try {
            return service.dispatchGesture(gesture, null, null);
        } catch (Exception ignored) {
            return false;
        }
    }

    public static boolean isEnabledForThisApp() {
        return activeService != null;
    }

    @Override public void onDestroy() {
        if (activeService == this) activeService = null;
        super.onDestroy();
    }
}
