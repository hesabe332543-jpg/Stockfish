package com.stockfish.chessmind;

import org.junit.Test;
import static org.junit.Assert.*;

public class BoardRecognitionGateTest {
    private String[] kingsOnly() {
        String[] labels = new String[64];
        for (int i = 0; i < 64; i++) labels[i] = "EMPTY";
        labels[4] = "BLACK_KING";
        labels[60] = "WHITE_KING";
        return labels;
    }

    private float[] highConfidence() {
        float[] confidence = new float[64];
        for (int i = 0; i < 64; i++) confidence[i] = 0.99f;
        return confidence;
    }

    @Test public void acceptsCompleteHighConfidenceBoardPlacement() {
        BoardRecognitionGate.Result result =
                BoardRecognitionGate.validate(kingsOnly(), highConfidence());
        assertTrue(result.accepted);
        assertEquals("4k3/8/8/8/8/8/8/4K3", result.placementFen);
    }

    @Test public void rejectsUnknownAndOccludedSquares() {
        String[] labels = kingsOnly();
        labels[20] = "UNKNOWN";
        assertFalse(BoardRecognitionGate.validate(labels, highConfidence()).accepted);
        labels[20] = "OCCLUDED";
        assertFalse(BoardRecognitionGate.validate(labels, highConfidence()).accepted);
    }

    @Test public void rejectsLowOrInvalidConfidence() {
        float[] confidence = highConfidence();
        confidence[12] = 0.89f;
        assertFalse(BoardRecognitionGate.validate(kingsOnly(), confidence).accepted);
        confidence[12] = Float.NaN;
        assertFalse(BoardRecognitionGate.validate(kingsOnly(), confidence).accepted);
    }

    @Test public void rejectsIncompletePredictionArrays() {
        assertFalse(BoardRecognitionGate.validate(new String[63], new float[63]).accepted);
    }

    @Test public void rejectsMissingKing() {
        String[] labels = kingsOnly();
        labels[4] = "EMPTY";
        assertFalse(BoardRecognitionGate.validate(labels, highConfidence()).accepted);
    }
}
