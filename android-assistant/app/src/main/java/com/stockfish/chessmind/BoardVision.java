package com.stockfish.chessmind;

import android.graphics.Bitmap;
import android.os.SystemClock;

/**
 * Fail-closed bridge from a game's accessibility tree to Stockfish.
 * Screenshot frames are received for diagnostics only; they are not guessed
 * into piece positions. A position is accepted only as a complete valid FEN.
 */
public final class BoardVision {
    private static final Object FEN_LOCK = new Object();
    private static volatile String currentFen;
    private static volatile long fenReadAt;
    private static volatile long lastFrameAt;
    private static volatile int lastFrameWidth;
    private static volatile int lastFrameHeight;

    private BoardVision() {}

    /** Receives consented frames; piece recognition is intentionally not inferred here. */
    public static void onFrame(Bitmap frame) {
        if (frame == null || frame.isRecycled()) return;
        onFrameDimensions(frame.getWidth(), frame.getHeight());
    }

    /** Low-memory capture callback; no full-screen Bitmap copy is necessary yet. */
    public static void onFrameDimensions(int width, int height) {
        if (width <= 0 || height <= 0) return;
        lastFrameWidth = width;
        lastFrameHeight = height;
        lastFrameAt = SystemClock.elapsedRealtime();
    }

    /** Extracts a complete FEN only when a game's accessibility labels expose it. */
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

    /** Returns a fresh FEN; old positions are never used for automation. */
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

    public static int getLastFrameWidth() { return lastFrameWidth; }
    public static int getLastFrameHeight() { return lastFrameHeight; }
    public static long getLastFrameAt() { return lastFrameAt; }
}
