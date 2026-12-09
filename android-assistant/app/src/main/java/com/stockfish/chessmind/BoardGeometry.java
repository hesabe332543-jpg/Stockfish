package com.stockfish.chessmind;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.DisplayMetrics;
import android.view.WindowManager;

/** Stores a four-corner board calibration and maps squares through perspective. */
public final class BoardGeometry {
    private static final String PREFS = "board_geometry";
    private static final String KEY_READY = "ready";
    private static final String[] CORNER_KEYS = {
            "top_left_x", "top_left_y",
            "top_right_x", "top_right_y",
            "bottom_right_x", "bottom_right_y",
            "bottom_left_x", "bottom_left_y"
    };

    private BoardGeometry() {}

    /** Backward-compatible axis-aligned calibration. */
    public static boolean save(Context context, float left, float top, float right, float bottom,
                               int screenWidth, int screenHeight, boolean whiteAtBottom) {
        return saveQuadrilateral(context, new float[] {
                left, top, right, top, right, bottom, left, bottom
        }, screenWidth, screenHeight, whiteAtBottom);
    }

    /** Saves corners in clockwise screen order: TL, TR, BR, BL. */
    public static boolean saveQuadrilateral(Context context, float[] corners,
                                             int screenWidth, int screenHeight,
                                             boolean whiteAtBottom) {
        if (context == null || !BoardPerspective.isValid(corners, screenWidth, screenHeight)) {
            return false;
        }
        SharedPreferences.Editor edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        edit.putBoolean(KEY_READY, true);
        for (int i = 0; i < CORNER_KEYS.length; i++) edit.putFloat(CORNER_KEYS[i], corners[i]);
        edit.putInt("screen_width", screenWidth);
        edit.putInt("screen_height", screenHeight);
        edit.putBoolean("white_at_bottom", whiteAtBottom);
        return edit.commit();
    }

    public static boolean isCalibrated(Context context) {
        if (context == null) return false;
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!p.getBoolean(KEY_READY, false)) return false;
        DisplayMetrics metrics = currentMetrics(context);
        if (p.getInt("screen_width", -1) != metrics.widthPixels
                || p.getInt("screen_height", -1) != metrics.heightPixels) return false;
        return BoardPerspective.isValid(readCorners(p), metrics.widthPixels, metrics.heightPixels);
    }

    public static float[] getGridPoint(Context context, float u, float v) {
        if (!isCalibrated(context)) return null;
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return BoardPerspective.map(readCorners(p), u, v);
    }

    /** Returns a grid center where column/row are zero-based from the visual top-left. */
    public static float[] getGridCenter(Context context, int column, int row) {
        if (column < 0 || column > 7 || row < 0 || row > 7) return null;
        return getGridPoint(context, (column + 0.5f) / 8f, (row + 0.5f) / 8f);
    }

    public static float[] centerForSquare(Context context, String square) {
        if (square == null || !square.matches("[a-h][1-8]") || !isCalibrated(context)) return null;
        boolean whiteAtBottom = isWhiteAtBottom(context);
        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '0';
        int column = whiteAtBottom ? file : 7 - file;
        int row = whiteAtBottom ? 8 - rank : rank - 1;
        return getGridCenter(context, column, row);
    }

    public static boolean isWhiteAtBottom(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean("white_at_bottom", true);
    }

    public static int getCalibratedScreenWidth(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt("screen_width", -1);
    }

    public static int getCalibratedScreenHeight(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt("screen_height", -1);
    }

    public static float[] getCalibrationCorners(Context context) {
        if (!isCalibrated(context)) return null;
        return readCorners(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE));
    }

    public static void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    private static float[] readCorners(SharedPreferences p) {
        float[] corners = new float[8];
        for (int i = 0; i < CORNER_KEYS.length; i++) corners[i] = p.getFloat(CORNER_KEYS[i], -1);
        return corners;
    }

    private static DisplayMetrics currentMetrics(Context context) {
        DisplayMetrics metrics = new DisplayMetrics();
        WindowManager manager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        manager.getDefaultDisplay().getRealMetrics(metrics);
        return metrics;
    }
}
