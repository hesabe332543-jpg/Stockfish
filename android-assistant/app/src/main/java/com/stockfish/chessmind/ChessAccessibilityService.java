package com.stockfish.chessmind;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** User-enabled input service for reading accessibility labels and tapping/dragging game pieces. */
public class ChessAccessibilityService extends AccessibilityService {
    private static volatile ChessAccessibilityService activeService;
    private long lastTreeScanAt;

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        activeService = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        int type = event.getEventType();
        int usefulTypes = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                | AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                | AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED;
        if ((type & usefulTypes) == 0) return;

        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastTreeScanAt < 250) return;
        lastTreeScanAt = now;

        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null) {
                BoardVision.clearPosition();
                return;
            }
            StringBuilder accessibleText = new StringBuilder(2048);
            int[] visited = new int[] {0};
            collectText(root, accessibleText, visited);
            // An empty/non-FEN tree must invalidate the previous position immediately.
            // Otherwise a board from a previous screen could remain actionable briefly.
            BoardVision.onAccessibilityText(accessibleText);
        } catch (Exception ignored) {
            // A transient or unreadable tree is not evidence of a current chess position.
            BoardVision.clearPosition();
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

    @Override public void onInterrupt() { }

    public static boolean tapAndWait(float x, float y, long timeoutMs) {
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 100))
                .build();
        return dispatchAndWait(gesture, timeoutMs);
    }

    /** Drag one chess piece from its square center to the destination square center. */
    public static boolean dragAndWait(float fromX, float fromY, float toX, float toY,
                                      long durationMs, long timeoutMs) {
        Path path = new Path();
        path.moveTo(fromX, fromY);
        path.lineTo(toX, toY);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(
                        path, 0, Math.max(180, durationMs)))
                .build();
        return dispatchAndWait(gesture, timeoutMs);
    }

    private static boolean dispatchAndWait(GestureDescription gesture, long timeoutMs) {
        ChessAccessibilityService service = activeService;
        if (service == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false;

        CountDownLatch latch = new CountDownLatch(1);
        AtomicBoolean completed = new AtomicBoolean(false);
        Handler main = new Handler(Looper.getMainLooper());

        main.post(() -> {
            try {
                boolean dispatched = service.dispatchGesture(
                        gesture,
                        new GestureResultCallback() {
                            @Override public void onCompleted(GestureDescription description) {
                                completed.set(true);
                                latch.countDown();
                            }
                            @Override public void onCancelled(GestureDescription description) {
                                latch.countDown();
                            }
                        },
                        main
                );
                if (!dispatched) latch.countDown();
            } catch (Exception ignored) {
                latch.countDown();
            }
        });

        try {
            return latch.await(timeoutMs, TimeUnit.MILLISECONDS) && completed.get();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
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
