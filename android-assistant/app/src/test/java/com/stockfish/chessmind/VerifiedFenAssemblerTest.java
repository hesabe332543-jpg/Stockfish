package com.stockfish.chessmind;

import org.junit.Test;
import static org.junit.Assert.*;

public class VerifiedFenAssemblerTest {
    private RecognizedBoard kingsOnlyBoard() {
        String[] labels = new String[64];
        for (int i = 0; i < 64; i++) labels[i] = "EMPTY";
        labels[4] = "BLACK_KING";
        labels[60] = "WHITE_KING";
        PieceClassifier.Prediction[] predictions = new PieceClassifier.Prediction[64];
        for (int i = 0; i < 64; i++) {
            predictions[i] = new PieceClassifier.Prediction(labels[i], 0.99f, 0.50f);
        }
        return RecognizedBoard.fromPredictions(predictions);
    }

    @Test public void assemblesFenWhenEveryMetadataFieldIsKnown() {
        RecognizedBoard board = kingsOnlyBoard();
        assertNotNull(board);
        assertEquals("4k3/8/8/8/8/8/8/4K3 w - - 0 1",
                VerifiedFenAssembler.assemble(board, "w", "-", "-", 0, 1));
    }

    @Test public void refusesUnknownMetadataInsteadOfGuessing() {
        RecognizedBoard board = kingsOnlyBoard();
        assertNull(VerifiedFenAssembler.assemble(board, null, "-", "-", 0, 1));
        assertNull(VerifiedFenAssembler.assemble(board, "w", null, "-", 0, 1));
        assertNull(VerifiedFenAssembler.assemble(board, "w", "-", null, 0, 1));
    }

    @Test public void refusesInconsistentCastlingAndEnPassantMetadata() {
        RecognizedBoard board = kingsOnlyBoard();
        assertNull(VerifiedFenAssembler.assemble(board, "w", "K", "-", 0, 1));
        assertNull(VerifiedFenAssembler.assemble(board, "w", "-", "e3", 0, 1));
    }
}
