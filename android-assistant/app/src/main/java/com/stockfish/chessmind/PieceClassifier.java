package com.stockfish.chessmind;

import android.graphics.Bitmap;

/** On-device classifier contract for one rectified chess-square image. */
public interface PieceClassifier extends AutoCloseable {
    Prediction classify(Bitmap squareImage) throws Exception;
    String getModelVersion();
    @Override void close();

    final class Prediction {
        public final String label;
        public final float confidence;
        public final float margin;

        public Prediction(String label, float confidence, float margin) {
            this.label = label;
            this.confidence = confidence;
            this.margin = margin;
        }

        public boolean isUsable(float minimumConfidence, float minimumMargin) {
            return label != null && !PieceLabel.isUncertain(label)
                    && confidence >= minimumConfidence && margin >= minimumMargin;
        }
    }
}
