package com.stockfish.chessmind;

import android.graphics.Bitmap;
import android.os.SystemClock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fail-closed bridge from a game's accessibility tree to Stockfish.
 * Screenshot frames are received for diagnostics and future per-game vision
 * adapters; they are not guessed into piece locations.
 */
public final class BoardVision {
    private static final Pattern FEN_PATTERN = Pattern.compile(
            "([rnbqkpRNBQKP1-8]+(?:/[rnbqkpRNBQKP1-8]+){7})\\s+([wb])\\s+([KQkq-]+)\\s+(-|[a-h][36])\\s+(\\d+)\\s+(\\d+)"
    );
    private static final Object FEN_LOCK = new Object();
    private static volatile String currentFen;
    private static volatile long fenReadAt;
    private static volatile long lastFrameAt;
    private static volatile int lastFrameWidth;
    private static volatile int lastFrameHeight;

    private BoardVision() {}

    /** Receives each consented screen frame. This does not claim piece recognition. */
    public static void onFrame(Bitmap frame) {
        if (frame == null || frame.isRecycled()) return;
        lastFrameWidth = frame.getWidth();
        lastFrameHeight = frame.getHeight();
        lastFrameAt = SystemClock.elapsedRealtime();
    }

    /** Extracts a complete FEN only when a game's accessibility labels expose it. */
    public static void onAccessibilityText(CharSequence text) {
        if (text == null || text.length() == 0) return;
        Matcher matcher = FEN_PATTERN.matcher(text);
        while (matcher.find()) {
            String candidate = matcher.group();
            if (isSyntacticallyValidFen(candidate)) {
                synchronized (FEN_LOCK) {
                    if (!candidate.equals(currentFen)) {
                        currentFen = candidate;
                        fenReadAt = SystemClock.elapsedRealtime();
                        FEN_LOCK.notifyAll();
                    } else {
                        fenReadAt = SystemClock.elapsedRealtime();
                    }
                }
                return;
            }
        }
        // A new accessibility tree without a complete FEN invalidates an older position.
        clearPosition();
    }

    /** Returns a recent FEN only; stale positions are never used for automation. */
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

    private static boolean isSyntacticallyValidFen(String fen) {
        try {
            String[] fields = fen.trim().split("\\s+");
            if (fields.length != 6 || !fields[1].matches("[wb]")) return false;
            if (!fields[2].matches("-|K?Q?k?q?")) return false;
            if (!fields[3].matches("-|[a-h][36]")) return false;
            if (!fields[4].matches("\\d+") || !fields[5].matches("[1-9]\\d*")) return false;

            String[] ranks = fields[0].split("/");
            if (ranks.length != 8) return false;
            int whiteKings = 0;
            int blackKings = 0;
            for (String rank : ranks) {
                int files = 0;
                for (int i = 0; i < rank.length(); i++) {
                    char c = rank.charAt(i);
                    if (c >= '1' && c <= '8') files += c - '0';
                    else if ("prnbqkPRNBQK".indexOf(c) >= 0) {
                        files++;
                        if (c == 'K') whiteKings++;
                        if (c == 'k') blackKings++;
                    } else return false;
                }
                if (files != 8) return false;
            }
            return whiteKings == 1 && blackKings == 1;
        } catch (Exception ignored) {
            return false;
        }
    }
}
