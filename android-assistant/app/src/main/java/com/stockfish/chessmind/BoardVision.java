package com.stockfish.chessmind;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.SystemClock;

/**
 * Bridges consented screenshot frames, optional on-device piece classification,
 * and the game's accessibility-derived FEN. It never invents missing FEN fields.
 */
public final class BoardVision {
    private static final Object FEN_LOCK = new Object();
    private static final long FEATURE_INTERVAL_MS = 900;
    private static final long CLASSIFICATION_INTERVAL_MS = 2800;
    private static final int CLASSIFIER_PATCH_SIZE = 96;

    private static volatile String currentFen;
    private static volatile long fenReadAt;
    private static volatile long fenChangedAt;
    private static volatile long lastFrameAt;
    private static volatile int lastFrameWidth;
    private static volatile int lastFrameHeight;
    private static volatile long lastFeatureAnalysisAt;
    private static volatile long lastClassificationAt;
    private static volatile long lastRecognizedAt;
    private static volatile long lastRecognizedFrameAt;
    private static volatile BoardFrameAnalyzer.Snapshot visualSnapshot;
    private static volatile RecognizedBoard recognizedBoard;
    private static volatile PieceClassifier pieceClassifier;
    private static volatile String classifierStatus = "لم يتم تحميل نموذج تمييز القطع.";

    private BoardVision() {}

    /** Receives consented frames and samples/classifies only on a worker thread. */
    public static void onFrame(Context context, Bitmap frame) {
        if (frame == null || frame.isRecycled()) return;
        onFrameDimensions(frame.getWidth(), frame.getHeight());
        long now = SystemClock.elapsedRealtime();

        if (now - lastFeatureAnalysisAt >= FEATURE_INTERVAL_MS) {
            lastFeatureAnalysisAt = now;
            try {
                visualSnapshot = BoardFrameAnalyzer.analyze(context, frame);
            } catch (RuntimeException ignored) {
                visualSnapshot = null;
            }
        }

        PieceClassifier classifier = pieceClassifier;
        if (classifier != null && now - lastClassificationAt >= CLASSIFICATION_INTERVAL_MS) {
            lastClassificationAt = now;
            classifyVisibleBoard(context, frame, classifier, now);
        }
    }

    private static void classifyVisibleBoard(Context context, Bitmap frame,
                                              PieceClassifier classifier, long frameCapturedAt) {
        if (context == null || !BoardGeometry.isCalibrated(context)
                || frameCapturedAt < fenChangedAt) {
            recognizedBoard = null;
            return;
        }

        PieceClassifier.Prediction[] predictions = new PieceClassifier.Prediction[64];
        try {
            // Pass canonical cells a8, b8, ... h1. BoardFrameAnalyzer alone
            // converts each cell to its visible location, exactly once.
            for (int index = 0; index < 64; index++) {
                int canonicalColumn = index % 8;
                int canonicalRow = index / 8;
                Bitmap patch = BoardFrameAnalyzer.extractSquarePatch(
                        context, frame, canonicalColumn, canonicalRow, CLASSIFIER_PATCH_SIZE);
                if (patch == null) {
                    recognizedBoard = null;
                    return;
                }
                try {
                    predictions[index] = classifier.classify(patch);
                } finally {
                    if (!patch.isRecycled()) patch.recycle();
                }
                if (classifier != pieceClassifier) {
                    recognizedBoard = null;
                    return;
                }
            }
            RecognizedBoard result = RecognizedBoard.fromPredictions(predictions);
            long completedAt = SystemClock.elapsedRealtime();
            // Discard an image if the game position changed while its 64 squares were classified.
            if (frameCapturedAt < fenChangedAt) {
                recognizedBoard = null;
                lastRecognizedAt = 0;
                lastRecognizedFrameAt = 0;
                return;
            }
            recognizedBoard = result;
            lastRecognizedAt = completedAt;
            lastRecognizedFrameAt = frameCapturedAt;
        } catch (Exception ignored) {
            recognizedBoard = null;
        }
    }

    public static void setPieceClassifier(PieceClassifier classifier) {
        PieceClassifier previous = pieceClassifier;
        pieceClassifier = classifier;
        recognizedBoard = null;
        lastClassificationAt = 0;
        lastRecognizedAt = 0;
        lastRecognizedFrameAt = 0;
        classifierStatus = classifier == null
                ? "نموذج تمييز القطع غير مثبت."
                : "نموذج تمييز القطع جاهز: " + classifier.getModelVersion();
        if (previous != null && previous != classifier) {
            try { previous.close(); } catch (Exception ignored) { }
        }
    }

    public static boolean isClassifierAvailable() {
        return pieceClassifier != null;
    }

    public static void setClassifierStatus(String status) {
        classifierStatus = status == null ? "حالة نموذج الرؤية غير معروفة." : status;
    }

    public static String getClassifierStatus() {
        return classifierStatus;
    }

    public static RecognizedBoard getRecognizedBoard() {
        return recognizedBoard;
    }

    /** True only when a full 64-square visual read agrees with a fresh game FEN. */
    public static boolean isCurrentFenVisuallyConfirmed() {
        String fen = getCurrentFen();
        RecognizedBoard board = recognizedBoard;
        long age = SystemClock.elapsedRealtime() - lastRecognizedFrameAt;
        return pieceClassifier == null || (fen != null && board != null
                && age >= 0 && age < 5000 && lastRecognizedFrameAt >= fenChangedAt
                && board.matchesFen(fen));
    }

    /**
     * Waits briefly for the camera classifier to confirm the same board as the
     * game's FEN. With no trained model packaged, accessibility FEN remains the
     * existing source of truth and this method does not invent visual certainty.
     */
    public static boolean waitForVisualConfirmation(String expectedFen, long timeoutMs)
            throws InterruptedException {
        if (pieceClassifier == null) return true;
        long deadline = SystemClock.elapsedRealtime() + Math.max(0, timeoutMs);
        while (SystemClock.elapsedRealtime() <= deadline) {
            if (!expectedFen.equals(getCurrentFen())) return false;
            RecognizedBoard board = recognizedBoard;
            long age = SystemClock.elapsedRealtime() - lastRecognizedFrameAt;
            if (board != null && age >= 0 && age < 5000
                    && lastRecognizedFrameAt >= fenChangedAt && board.matchesFen(expectedFen)) return true;
            Thread.sleep(150);
        }
        return false;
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
                fenChangedAt = fenReadAt;
                recognizedBoard = null;
                lastRecognizedAt = 0;
                lastRecognizedFrameAt = 0;
                lastClassificationAt = 0;
                FEN_LOCK.notifyAll();
            } else {
                fenReadAt = SystemClock.elapsedRealtime();
            }
        }
    }

    /** Returns a fresh accessibility-derived FEN; screenshot classification never fabricates fields. */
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
            fenChangedAt = 0;
            recognizedBoard = null;
            lastRecognizedAt = 0;
            lastRecognizedFrameAt = 0;
            FEN_LOCK.notifyAll();
        }
    }

    public static BoardFrameAnalyzer.Snapshot getVisualSnapshot() {
        return visualSnapshot;
    }

    public static void clearVisualSnapshot() {
        visualSnapshot = null;
        recognizedBoard = null;
        lastFrameAt = 0;
        lastFeatureAnalysisAt = 0;
        lastClassificationAt = 0;
        lastRecognizedAt = 0;
        lastRecognizedFrameAt = 0;
        lastFrameWidth = 0;
        lastFrameHeight = 0;
    }

    public static int getLastFrameWidth() { return lastFrameWidth; }
    public static int getLastFrameHeight() { return lastFrameHeight; }
    public static long getLastFrameAt() { return lastFrameAt; }
}
