package com.stockfish.chessmind;

import android.graphics.Bitmap;
import android.os.SystemClock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Safe bridge from Android UI/screen data to Stockfish.
 *
 * This first adapter accepts a complete FEN exposed by a game's accessibility
 * labels. Raw screenshots are received for future per-game vision adapters,
 * but are NOT guessed into piece positions. It fails closed when the board
 * cannot be read with certainty.
 */
public final class BoardVision {
    private static final Pattern FEN_PATTERN = Pattern.compile(
            "([rnbqkpRNBQKP1-8]+(?:/[rnbqkpRNBQKP1-8]+){7})\\s+([wb])\\s+([KQkq-]+)\\s+(-|[a-h][36])\\s+(\\d+)\\s+(\\d+)"
    );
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

    /** Extracts a complete FEN only when the game exposes it in accessibility text. */
    public static void onAccessibilityText(CharSequence text) {
        if (text == null || text.length() == 0) return;
        Matcher matcher = FEN_PATTERN.matcher(text);
        while (matcher.find()) {
            String candidate = matcher.group();
            if (isSyntacticallyValidFen(candidate)) {
                currentFen = candidate;
                fenReadAt = SystemClock.elapsedRealtime();
                return;
            }
        }
    }

    public static String getCurrentFen() {
        String fen = currentFen;
        long age = SystemClock.elapsedRealtime() - fenReadAt;
        return fen != null && age >= 0 && age < 2500 ? fen : null;
    }

    public static boolean isBoardPositionVerified() {
        return getCurrentFen() != null;
    }

    public static void clearPosition() {
        currentFen = null;
        fenReadAt = 0;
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
