package com.stockfish.chessmind;

import android.content.Context;
import android.graphics.Bitmap;

/**
 * Low-cost visual sampler and perspective-correct square cropper for a
 * user-calibrated 8x8 board. Feature sampling alone does not identify pieces.
 */
public final class BoardFrameAnalyzer {
    private BoardFrameAnalyzer() {}

    public static Snapshot analyze(Context context, Bitmap frame) {
        if (context == null || frame == null || frame.isRecycled()
                || !BoardGeometry.isCalibrated(context)) return null;

        int screenWidth = BoardGeometry.getCalibratedScreenWidth(context);
        int screenHeight = BoardGeometry.getCalibratedScreenHeight(context);
        if (screenWidth <= 0 || screenHeight <= 0) return null;

        float scaleX = frame.getWidth() / (float) screenWidth;
        float scaleY = frame.getHeight() / (float) screenHeight;
        float[] corners = BoardGeometry.getCalibrationCorners(context);
        if (corners == null) return null;
        SquareFeature[] features = new SquareFeature[64];
        int index = 0;
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                float[] screenPoint = BoardPerspective.map(
                        corners, (column + 0.5f) / 8f, (row + 0.5f) / 8f);
                if (screenPoint == null) return null;
                int cx = clamp(Math.round(screenPoint[0] * scaleX), 0, frame.getWidth() - 1);
                int cy = clamp(Math.round(screenPoint[1] * scaleY), 0, frame.getHeight() - 1);
                features[index++] = sampleSquare(frame, column, row, cx, cy);
            }
        }
        return new Snapshot(frame.getWidth(), frame.getHeight(), features);
    }

    /**
     * Extracts one square by canonical FEN coordinates (a8..h1). A board
     * calibrated with black at the bottom is rotated 180 degrees on screen,
     * so the canonical square is mapped before applying the perspective warp.
     */
    public static Bitmap extractSquarePatch(Context context, Bitmap frame,
                                            int column, int row, int outputSize) {
        if (context == null || frame == null || frame.isRecycled()
                || column < 0 || column > 7 || row < 0 || row > 7
                || outputSize < 16 || outputSize > 256
                || !BoardGeometry.isCalibrated(context)) return null;

        int screenWidth = BoardGeometry.getCalibratedScreenWidth(context);
        int screenHeight = BoardGeometry.getCalibratedScreenHeight(context);
        if (screenWidth <= 0 || screenHeight <= 0) return null;
        float scaleX = frame.getWidth() / (float) screenWidth;
        float scaleY = frame.getHeight() / (float) screenHeight;
        float[] corners = BoardGeometry.getCalibrationCorners(context);
        if (corners == null) return null;

        String square = "" + (char) ('a' + column) + (char) ('8' - row);
        int[] visibleCell = BoardPerspective.visualCellForSquare(
                square, BoardGeometry.isWhiteAtBottom(context));
        if (visibleCell == null) return null;
        int visibleColumn = visibleCell[0];
        int visibleRow = visibleCell[1];

        int[] pixels = new int[outputSize * outputSize];
        final float inset = 0.06f;
        for (int y = 0; y < outputSize; y++) {
            float vWithin = y / (float) (outputSize - 1);
            float v = (visibleRow + inset + vWithin * (1f - 2f * inset)) / 8f;
            for (int x = 0; x < outputSize; x++) {
                float uWithin = x / (float) (outputSize - 1);
                float u = (visibleColumn + inset + uWithin * (1f - 2f * inset)) / 8f;
                float[] point = BoardPerspective.map(corners, u, v);
                if (point == null) return null;
                int px = clamp(Math.round(point[0] * scaleX), 0, frame.getWidth() - 1);
                int py = clamp(Math.round(point[1] * scaleY), 0, frame.getHeight() - 1);
                pixels[y * outputSize + x] = frame.getPixel(px, py);
            }
        }
        Bitmap patch = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888);
        patch.setPixels(pixels, 0, outputSize, 0, 0, outputSize, outputSize);
        return patch;
    }

    private static SquareFeature sampleSquare(Bitmap bitmap, int column, int row, int cx, int cy) {
        int radius = Math.max(2, Math.min(bitmap.getWidth(), bitmap.getHeight()) / 160);
        int step = Math.max(1, radius / 3);
        double sumLuma = 0, sumLuma2 = 0, sumSaturation = 0;
        int edgeCount = 0, count = 0;
        for (int y = -radius; y <= radius; y += step) {
            for (int x = -radius; x <= radius; x += step) {
                int px = clamp(cx + x, 0, bitmap.getWidth() - 1);
                int py = clamp(cy + y, 0, bitmap.getHeight() - 1);
                int color = bitmap.getPixel(px, py);
                int red = (color >> 16) & 255;
                int green = (color >> 8) & 255;
                int blue = color & 255;
                double luma = 0.299 * red + 0.587 * green + 0.114 * blue;
                double saturation = Math.max(red, Math.max(green, blue))
                        - Math.min(red, Math.min(green, blue));
                sumLuma += luma;
                sumLuma2 += luma * luma;
                sumSaturation += saturation;
                if (x + step <= radius) {
                    int neighbor = bitmap.getPixel(clamp(px + step, 0, bitmap.getWidth() - 1), py);
                    if (colorDistance(color, neighbor) > 65) edgeCount++;
                }
                count++;
            }
        }
        double mean = sumLuma / Math.max(1, count);
        double variance = Math.max(0, sumLuma2 / Math.max(1, count) - mean * mean);
        float saturationMean = (float) (sumSaturation / Math.max(1, count));
        float edgeDensity = edgeCount / (float) Math.max(1, count);
        return new SquareFeature(column, row, (float) mean,
                (float) Math.sqrt(variance), saturationMean, edgeDensity);
    }

    private static int colorDistance(int a, int b) {
        return Math.abs(((a >> 16) & 255) - ((b >> 16) & 255))
                + Math.abs(((a >> 8) & 255) - ((b >> 8) & 255))
                + Math.abs((a & 255) - (b & 255));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static final class SquareFeature {
        public final int column;
        public final int row;
        public final float meanLuma;
        public final float lumaDeviation;
        public final float meanSaturation;
        public final float edgeDensity;

        SquareFeature(int column, int row, float meanLuma, float lumaDeviation,
                      float meanSaturation, float edgeDensity) {
            this.column = column;
            this.row = row;
            this.meanLuma = meanLuma;
            this.lumaDeviation = lumaDeviation;
            this.meanSaturation = meanSaturation;
            this.edgeDensity = edgeDensity;
        }
    }

    public static final class Snapshot {
        public final int frameWidth;
        public final int frameHeight;
        public final SquareFeature[] squares;
        public final boolean pieceClassificationAvailable = false;

        Snapshot(int frameWidth, int frameHeight, SquareFeature[] squares) {
            this.frameWidth = frameWidth;
            this.frameHeight = frameHeight;
            this.squares = squares;
        }

        public int getSquareCount() { return squares == null ? 0 : squares.length; }
    }
}
