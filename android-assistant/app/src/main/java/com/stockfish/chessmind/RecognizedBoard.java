package com.stockfish.chessmind;

/**
 * Accepted board result from a piece classifier. A board is rejected when any
 * square is uncertain, confidence is low, the winning class is ambiguous, or
 * the board placement is structurally impossible for standard chess.
 */
public final class RecognizedBoard {
    public static final float MIN_CONFIDENCE = BoardRecognitionGate.MIN_CONFIDENCE;
    public static final float MIN_MARGIN = 0.12f;

    public final String placementFen;
    public final float meanConfidence;
    public final int classifiedSquares;

    private RecognizedBoard(String placementFen, float meanConfidence, int classifiedSquares) {
        this.placementFen = placementFen;
        this.meanConfidence = meanConfidence;
        this.classifiedSquares = classifiedSquares;
    }

    /** Predictions must be ordered a8, b8, ... h1. */
    public static RecognizedBoard fromPredictions(PieceClassifier.Prediction[] predictions) {
        if (predictions == null || predictions.length != 64) return null;
        String[] labels = new String[64];
        float[] confidences = new float[64];
        double confidenceSum = 0;

        for (int i = 0; i < predictions.length; i++) {
            PieceClassifier.Prediction prediction = predictions[i];
            if (prediction == null
                    || !prediction.isUsable(MIN_CONFIDENCE, MIN_MARGIN)) return null;
            labels[i] = prediction.label;
            confidences[i] = prediction.confidence;
            confidenceSum += prediction.confidence;
        }

        BoardRecognitionGate.Result gate = BoardRecognitionGate.validate(labels, confidences);
        if (!gate.accepted) return null;
        if (!FenParser.isValid(gate.placementFen + " w - - 0 1")) return null;

        return new RecognizedBoard(
                gate.placementFen, (float) (confidenceSum / 64.0), 64);
    }

    public boolean matchesFen(String fen) {
        if (fen == null || !FenParser.isValid(fen)) return false;
        String[] fields = fen.trim().split("\\s+");
        return fields.length == 6 && placementFen.equals(fields[0]);
    }
}
