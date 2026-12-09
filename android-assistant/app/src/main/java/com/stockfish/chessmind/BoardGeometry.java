package com.stockfish.chessmind;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.DisplayMetrics;
import android.view.WindowManager;

/** Stores user-calibrated board bounds and converts UCI squares to screen coordinates. */
public final class BoardGeometry {
    private static final String PREFS = "board_geometry";
    private static final String KEY_READY = "ready";
    private BoardGeometry() {}

    public static boolean save(Context context, float left, float top, float right, float bottom,
                               int screenWidth, int screenHeight, boolean whiteAtBottom) {
        float width = right - left;
        float height = bottom - top;
        if (left < 0 || top < 0 || right > screenWidth || bottom > screenHeight
                || width < 160 || height < 160) return false;
        float ratio = Math.abs(width - height) / Math.max(width, height);
        if (ratio > 0.15f) return false;

        SharedPreferences.Editor edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        edit.putBoolean(KEY_READY, true);
        edit.putFloat("left", left);
        edit.putFloat("top", top);
        edit.putFloat("right", right);
        edit.putFloat("bottom", bottom);
        edit.putInt("screen_width", screenWidth);
        edit.putInt("screen_height", screenHeight);
        edit.putBoolean("white_at_bottom", whiteAtBottom);
        return edit.commit();
    }

    public static boolean isCalibrated(Context context) {
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!p.getBoolean(KEY_READY, false)) return false;
        DisplayMetrics metrics = currentMetrics(context);
        return p.getInt("screen_width", -1) == metrics.widthPixels
                && p.getInt("screen_height", -1) == metrics.heightPixels;
    }

    public static float[] centerForSquare(Context context, String square) {
        if (square == null || !square.matches("[a-h][1-8]") || !isCalibrated(context)) return null;
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        float left = p.getFloat("left", 0);
        float top = p.getFloat("top", 0);
        float right = p.getFloat("right", 0);
        float bottom = p.getFloat("bottom", 0);
        boolean whiteAtBottom = p.getBoolean("white_at_bottom", true);

        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '0';
        int column = whiteAtBottom ? file : 7 - file;
        int row = whiteAtBottom ? 8 - rank : rank - 1;
        float cellWidth = (right - left) / 8f;
        float cellHeight = (bottom - top) / 8f;
        return new float[] {
                left + (column + 0.5f) * cellWidth,
                top + (row + 0.5f) * cellHeight
        };
    }

    public static boolean isWhiteAtBottom(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean("white_at_bottom", true);
    }

    public static void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    private static DisplayMetrics currentMetrics(Context context) {
        DisplayMetrics metrics = new DisplayMetrics();
        WindowManager manager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        manager.getDefaultDisplay().getRealMetrics(metrics);
        return metrics;
    }
}
