package com.stockfish.chessmind;

/** Perspective mapping for a manually calibrated quadrilateral board.
 * Corner order is top-left, top-right, bottom-right, bottom-left.
 * This is geometry only; it does not identify chess pieces.
 */
public final class BoardPerspective {
    private BoardPerspective() {}

    public static boolean isValid(float[] p, int screenWidth, int screenHeight) {
        if (p == null || p.length != 8 || screenWidth <= 0 || screenHeight <= 0) return false;
        for (int i = 0; i < 8; i += 2) {
            if (Float.isNaN(p[i]) || Float.isInfinite(p[i])
                    || Float.isNaN(p[i + 1]) || Float.isInfinite(p[i + 1])
                    || p[i] < 0 || p[i + 1] < 0
                    || p[i] >= screenWidth || p[i + 1] >= screenHeight) return false;
        }

        double area = 0;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            area += p[2 * i] * p[2 * j + 1] - p[2 * j] * p[2 * i + 1];
            int k = (i + 2) % 4;
            double ax = p[2 * j] - p[2 * i];
            double ay = p[2 * j + 1] - p[2 * i + 1];
            double bx = p[2 * k] - p[2 * j];
            double by = p[2 * k + 1] - p[2 * j + 1];
            double cross = ax * by - ay * bx;
            if (Math.abs(cross) < 100.0) return false;
            if (i == 0) continue;
            double first = crossAt(p, 0);
            if (first * cross <= 0) return false;
        }
        // Image coordinates have y increasing downward. TL -> TR -> BR -> BL
        // therefore has positive signed area. Reject reversed corner order:
        // it would mirror the board and corrupt every square label.
        return area >= 160.0 * 160.0 * 0.5;
    }

    private static double crossAt(float[] p, int i) {
        int j = (i + 1) % 4;
        int k = (i + 2) % 4;
        double ax = p[2 * j] - p[2 * i];
        double ay = p[2 * j + 1] - p[2 * i + 1];
        double bx = p[2 * k] - p[2 * j];
        double by = p[2 * k + 1] - p[2 * j + 1];
        return ax * by - ay * bx;
    }

    /**
     * Maps a canonical chess square to its visual cell after the user chooses
     * which side of the board is at the bottom. Return order is {column, row}
     * measured from the visible top-left corner.
     */
    public static int[] visualCellForSquare(String square, boolean whiteAtBottom) {
        if (square == null || !square.matches("[a-h][1-8]")) return null;
        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '0';
        int column = whiteAtBottom ? file : 7 - file;
        int row = whiteAtBottom ? 8 - rank : rank - 1;
        return new int[] {column, row};
    }

    /** Maps normalized board coordinates (u,v) in the unit square to screen pixels. */
    public static float[] map(float[] p, float u, float v) {
        if (p == null || p.length != 8 || u < 0 || u > 1 || v < 0 || v > 1) return null;

        double x0 = p[0], y0 = p[1];
        double x1 = p[2], y1 = p[3];
        double x2 = p[4], y2 = p[5];
        double x3 = p[6], y3 = p[7];

        double dx1 = x1 - x2, dx2 = x3 - x2, dx3 = x0 - x1 + x2 - x3;
        double dy1 = y1 - y2, dy2 = y3 - y2, dy3 = y0 - y1 + y2 - y3;
        double denominator = dx1 * dy2 - dx2 * dy1;
        double g = 0, h = 0;
        if (Math.abs(dx3) > 0.0001 || Math.abs(dy3) > 0.0001) {
            if (Math.abs(denominator) < 0.000001) return null;
            g = (dx3 * dy2 - dx2 * dy3) / denominator;
            h = (dx1 * dy3 - dx3 * dy1) / denominator;
        }

        double a = x1 - x0 + g * x1;
        double b = x3 - x0 + h * x3;
        double c = x0;
        double d = y1 - y0 + g * y1;
        double e = y3 - y0 + h * y3;
        double f = y0;
        double divisor = g * u + h * v + 1.0;
        if (Math.abs(divisor) < 0.000001) return null;
        return new float[] {
                (float) ((a * u + b * v + c) / divisor),
                (float) ((d * u + e * v + f) / divisor)
        };
    }
}
