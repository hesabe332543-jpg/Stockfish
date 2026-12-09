package com.stockfish.chessmind;
import android.graphics.Bitmap;

/** Vision boundary for different offline chess apps. */
public final class BoardVision {
    private BoardVision() {}
    public static void onFrame(Bitmap frame) {
        // TODO: detect board bounds, orientation, 8x8 squares and piece classes.
        // Do not send moves until the board reading is verified with high confidence.
    }
    public static boolean isBoardPositionVerified() { return false; }
}
