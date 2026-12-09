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
    @Test public void acceptsKnownPartialCastlingRights() {
        String[] labels = new String[64];
        for (int i = 0; i < 64; i++) labels[i] = "EMPTY";
        String[] blackBack = {"BLACK_ROOK","BLACK_KNIGHT","BLACK_BISHOP","BLACK_QUEEN",
                "BLACK_KING","BLACK_BISHOP","BLACK_KNIGHT","BLACK_ROOK"};
        String[] whiteBack = {"WHITE_ROOK","WHITE_KNIGHT","WHITE_BISHOP","WHITE_QUEEN",
                "WHITE_KING","WHITE_BISHOP","WHITE_KNIGHT","WHITE_ROOK"};
        for (int file = 0; file < 8; file++) {
            labels[file] = blackBack[file];
            labels[8 + file] = "BLACK_PAWN";
            labels[48 + file] = "WHITE_PAWN";
            labels[56 + file] = whiteBack[file];
        }
        PieceClassifier.Prediction[] predictions = new PieceClassifier.Prediction[64];
        for (int i = 0; i < 64; i++) {
            predictions[i] = new PieceClassifier.Prediction(labels[i], 0.99f, 0.50f);
        }
        RecognizedBoard board = RecognizedBoard.fromPredictions(predictions);
        assertNotNull(board);
        assertEquals("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQ - 0 1",
                VerifiedFenAssembler.assemble(board, "w", "KQ", "-", 0, 1));
        assertNull(VerifiedFenAssembler.assemble(board, "w", "KX", "-", 0, 1));
    }

}
