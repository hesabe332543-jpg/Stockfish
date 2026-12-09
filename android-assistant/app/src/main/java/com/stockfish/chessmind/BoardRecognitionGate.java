package com.stockfish.chessmind;

/**
 * Safety gate between a future visual classifier and chess analysis.
 * Predictions are not accepted unless all 64 squares are explicit and confident.
 * This class does not itself recognize pixels or create a complete FEN.
 */
public final class BoardRecognitionGate {
    public static final float MIN_CONFIDENCE = 0.88f;

    private BoardRecognitionGate() {}

    public static Result validate(String[] labels, float[] confidences) {
        if (labels == null || confidences == null || labels.length != 64
                || confidences.length != 64) {
            return Result.reject("يجب أن تتوفر تنبؤات لجميع المربعات الـ64.");
        }

        for (int i = 0; i < 64; i++) {
            String label = labels[i];
            float confidence = confidences[i];
            if (PieceLabel.isUncertain(label) || PieceLabel.toFenSymbol(label) == 0
                    && !PieceLabel.isEmpty(label)) {
                return Result.reject("يوجد مربع غير معروف أو محجوب: " + i);
            }
            if (Float.isNaN(confidence) || Float.isInfinite(confidence)
                    || confidence < MIN_CONFIDENCE || confidence > 1.0f) {
                return Result.reject("ثقة التعرف غير كافية في المربع: " + i);
            }
        }

        String placement = BoardPlacementEncoder.encode(labels);
        if (placement == null) {
            return Result.reject("ترتيب القطع غير صالح أو لا يحتوي ملكاً واحداً لكل لون.");
        }
        return Result.accept(placement);
    }

    public static final class Result {
        public final boolean accepted;
        public final String placementFen;
        public final String reason;

        private Result(boolean accepted, String placementFen, String reason) {
            this.accepted = accepted;
            this.placementFen = placementFen;
            this.reason = reason;
        }

        static Result accept(String placement) {
            return new Result(true, placement, null);
        }

        static Result reject(String reason) {
            return new Result(false, null, reason);
        }
    }
}
