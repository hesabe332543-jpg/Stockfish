package com.stockfish.chessmind;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.SystemClock;

/**
 * Bridge between accessibility-provided positions and consented screenshot features.
 * Screenshot features are diagnostics only until a trained piece classifier exists.
 */
public final class BoardVision {
    private static final Object FEN_LOCK = new Object();
    private static volatile String currentFen;
    private static volatile long fenReadAt;
    private static volatile long lastFrameAt;
    private static volatile int lastFrameWidth;
    private static volatile int lastFrameHeight;
    private static volatile long lastFeatureAnalysisAt;
    private static volatile BoardFrameAnalyzer.Snapshot visualSnapshot;

    private BoardVision() {}

    /** Receives consented frames and samples calibrated square appearance at a low rate. */
    public static void onFrame(Context context, Bitmap frame) {
        if (frame == null || frame.isRecycled()) return;
        onFrameDimensions(frame.getWidth(), frame.getHeight());
        long now = SystemClock.elapsedRealtime();
        if (now - lastFeatureAnalysisAt < 700) return;
        lastFeatureAnalysisAt = now;
        try {
            visualSnapshot = BoardFrameAnalyzer.analyze(context, frame);
        } catch (RuntimeException ignored) {
            visualSnapshot = null;
        }
    }

    public static void onFrameDimensions(int width, int height) {
        if (width <= 0 || height <= 0) return;
        lastFrameWidth = width;
        lastFrameHeight = height;
        lastFrameAt = SystemClock.elapsedRealtime();
    }

    /** A complete FEN is accepted only when exposed by the game's accessibility labels. */
    public static void onAccessibilityText(CharSequence text) {
        String verifiedFen = FenParser.extractVerifiedFen(text);
        if (verifiedFen == null) {
            clearPosition();
            return;
        }

        synchronized (FEN_LOCK) {
            if (!verifiedFen.equals(currentFen)) {
                currentFen = verifiedFen;
                fenReadAt = SystemClock.elapsedRealtime();
                FEN_LOCK.notifyAll();
            } else {
                fenReadAt = SystemClock.elapsedRealtime();
            }
        }
    }

    /** Returns a fresh accessibility-derived FEN; screenshot features never fabricate FEN. */
    public static String getCurrentFen() {
        String fen = currentFen;
        long age = SystemClock.elapsedRealtime() - fenReadAt;
        return fen != null && age >= 0 && age < 10000 ? fen : null;
    }

    public static String waitForDifferentFen(String previousFen, long timeoutMs)
            throws InterruptedException {
        long deadline = SystemClock.elapsedRealtime() + timeoutMs;
        synchronized (FEN_LOCK) {
            while (true) {
                long age = SystemClock.elapsedRealtime() - fenReadAt;
                if (currentFen != null && !currentFen.equals(previousFen)
                        && age >= 0 && age < 15000) return currentFen;
                long remaining = deadline - SystemClock.elapsedRealtime();
                if (remaining <= 0) return null;
                FEN_LOCK.wait(Math.min(remaining, 500));
            }
        }
    }

    public static boolean isBoardPositionVerified() {
        return getCurrentFen() != null;
    }

    public static void clearPosition() {
        synchronized (FEN_LOCK) {
            currentFen = null;
            fenReadAt = 0;
            FEN_LOCK.notifyAll();
        }
    }

    public static BoardFrameAnalyzer.Snapshot getVisualSnapshot() {
        return visualSnapshot;
    }

    public static void clearVisualSnapshot() {
        visualSnapshot = null;
        lastFrameAt = 0;
        lastFeatureAnalysisAt = 0;
        lastFrameWidth = 0;
        lastFrameHeight = 0;
    }

    public static int getLastFrameWidth() { return lastFrameWidth; }
    public static int getLastFrameHeight() { return lastFrameHeight; }
    public static long getLastFrameAt() { return lastFrameAt; }
}
