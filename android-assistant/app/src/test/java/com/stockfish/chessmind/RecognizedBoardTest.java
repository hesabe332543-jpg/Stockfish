package com.stockfish.chessmind;

import org.junit.Test;
import static org.junit.Assert.*;

public class RecognizedBoardTest {
    private static final String[] STARTING_LABELS = {
            "BLACK_ROOK","BLACK_KNIGHT","BLACK_BISHOP","BLACK_QUEEN","BLACK_KING","BLACK_BISHOP","BLACK_KNIGHT","BLACK_ROOK",
            "BLACK_PAWN","BLACK_PAWN","BLACK_PAWN","BLACK_PAWN","BLACK_PAWN","BLACK_PAWN","BLACK_PAWN","BLACK_PAWN",
            "EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY",
            "EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY",
            "EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY",
            "EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY","EMPTY",
            "WHITE_PAWN","WHITE_PAWN","WHITE_PAWN","WHITE_PAWN","WHITE_PAWN","WHITE_PAWN","WHITE_PAWN","WHITE_PAWN",
            "WHITE_ROOK","WHITE_KNIGHT","WHITE_BISHOP","WHITE_QUEEN","WHITE_KING","WHITE_BISHOP","WHITE_KNIGHT","WHITE_ROOK"
    };

    private PieceClassifier.Prediction[] predictions(String[] labels, float confidence, float margin) {
        PieceClassifier.Prediction[] result = new PieceClassifier.Prediction[labels.length];
        for (int i = 0; i < labels.length; i++) {
            result[i] = new PieceClassifier.Prediction(labels[i], confidence, margin);
        }
        return result;
    }

    @Test public void acceptsFullyConfidentStartingBoard() {
        RecognizedBoard board = RecognizedBoard.fromPredictions(
                predictions(STARTING_LABELS, 0.97f, 0.40f));
        assertNotNull(board);
        assertEquals("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR", board.placementFen);
    }

    @Test public void rejectsConfidenceBelowSharedGateThreshold() {
        assertNull(RecognizedBoard.fromPredictions(
                predictions(STARTING_LABELS, 0.89f, 0.40f)));
    }

    @Test public void rejectsLowConfidenceOrAmbiguousSquare() {
        PieceClassifier.Prediction[] low = predictions(STARTING_LABELS, 0.97f, 0.40f);
        low[27] = new PieceClassifier.Prediction("EMPTY", 0.70f, 0.40f);
        assertNull(RecognizedBoard.fromPredictions(low));

        PieceClassifier.Prediction[] ambiguous = predictions(STARTING_LABELS, 0.97f, 0.40f);
        ambiguous[27] = new PieceClassifier.Prediction("EMPTY", 0.97f, 0.04f);
        assertNull(RecognizedBoard.fromPredictions(ambiguous));
    }

    @Test public void rejectsUnknownSquaresAndStructurallyInvalidBoards() {
        PieceClassifier.Prediction[] unknown = predictions(STARTING_LABELS, 0.97f, 0.40f);
        unknown[27] = new PieceClassifier.Prediction("UNKNOWN", 0.99f, 0.80f);
        assertNull(RecognizedBoard.fromPredictions(unknown));

        String[] noWhiteKing = STARTING_LABELS.clone();
        noWhiteKing[60] = "EMPTY";
        PieceClassifier.Prediction[] missingKing = predictions(noWhiteKing, 0.97f, 0.40f);
        assertNull(RecognizedBoard.fromPredictions(missingKing));
    }

    @Test public void comparesBoardPlacementWithAccessibilityFen() {
        RecognizedBoard board = RecognizedBoard.fromPredictions(
                predictions(STARTING_LABELS, 0.97f, 0.40f));
        assertNotNull(board);
        assertTrue(board.matchesFen(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"));
        assertFalse(board.matchesFen(
                "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1"));
    }
}
