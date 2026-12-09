package com.stockfish.chessmind;

/**
 * Accepted board result from a piece classifier. A board is rejected when any
 * square is uncertain, confidence is too low, or the resulting placement is
 * structurally impossible for standard chess.
 */
public final class RecognizedBoard {
    public static final float MIN_CONFIDENCE = 0.88f;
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
        double confidenceSum = 0;

        for (int i = 0; i < predictions.length; i++) {
            PieceClassifier.Prediction prediction = predictions[i];
            if (prediction == null || !prediction.isUsable(MIN_CONFIDENCE, MIN_MARGIN)) {
                return null;
            }
            if (PieceLabel.toFenSymbol(prediction.label) == 0 && !PieceLabel.isEmpty(prediction.label)) {
                return null;
            }
            labels[i] = prediction.label;
            confidenceSum += prediction.confidence;
        }

        String placement = BoardPlacementEncoder.encode(labels);
        if (placement == null) return null;
        if (!FenParser.isValid(placement + " w - - 0 1")) return null;
        return new RecognizedBoard(placement, (float) (confidenceSum / 64.0), 64);
    }

    public boolean matchesFen(String fen) {
        if (fen == null || !FenParser.isValid(fen)) return false;
        String[] fields = fen.trim().split("\\s+");
        return fields.length == 6 && placementFen.equals(fields[0]);
    }
}
