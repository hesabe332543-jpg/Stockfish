package com.stockfish.chessmind;

import org.junit.Test;
import static org.junit.Assert.*;

public class BoardPlacementEncoderTest {
    @Test public void encodesStandardStartingPosition() {
        String[] labels = new String[64];
        for (int i = 0; i < 64; i++) labels[i] = "EMPTY";
        String[] blackBack = {"BLACK_ROOK","BLACK_KNIGHT","BLACK_BISHOP","BLACK_QUEEN",
                "BLACK_KING","BLACK_BISHOP","BLACK_KNIGHT","BLACK_ROOK"};
        String[] whiteBack = {"WHITE_ROOK","WHITE_KNIGHT","WHITE_BISHOP","WHITE_QUEEN",
                "WHITE_KING","WHITE_BISHOP","WHITE_KNIGHT","WHITE_ROOK"};
        for (int c = 0; c < 8; c++) {
            labels[c] = blackBack[c];
            labels[8 + c] = "BLACK_PAWN";
            labels[48 + c] = "WHITE_PAWN";
            labels[56 + c] = whiteBack[c];
        }
        assertEquals("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR",
                BoardPlacementEncoder.encode(labels));
    }

    @Test public void refusesUnknownOrOccludedSquares() {
        String[] labels = new String[64];
        for (int i = 0; i < 64; i++) labels[i] = "EMPTY";
        labels[4] = "BLACK_KING";
        labels[60] = "WHITE_KING";
        labels[20] = "UNKNOWN";
        assertNull(BoardPlacementEncoder.encode(labels));
        labels[20] = "OCCLUDED";
        assertNull(BoardPlacementEncoder.encode(labels));
    }

    @Test public void refusesMissingOrDuplicateKings() {
        String[] labels = new String[64];
        for (int i = 0; i < 64; i++) labels[i] = "EMPTY";
        labels[4] = "BLACK_KING";
        assertNull(BoardPlacementEncoder.encode(labels));
        labels[60] = "WHITE_KING";
        labels[59] = "WHITE_KING";
        assertNull(BoardPlacementEncoder.encode(labels));
    }

    @Test public void rejectsPawnsOnPromotionRanks() {
        String[] labels = new String[64];
        for (int i = 0; i < 64; i++) labels[i] = "EMPTY";
        labels[4] = "BLACK_KING";
        labels[60] = "WHITE_KING";
        labels[0] = "WHITE_PAWN";
        assertNull(BoardPlacementEncoder.encode(labels));
    }

    @Test public void rejectsAdjacentKings() {
        String[] labels = new String[64];
        for (int i = 0; i < 64; i++) labels[i] = "EMPTY";
        labels[27] = "BLACK_KING";
        labels[36] = "WHITE_KING";
        assertNull(BoardPlacementEncoder.encode(labels));
    }

    @Test public void mapsPieceLabelsToFenSymbols() {
        assertEquals('N', PieceLabel.toFenSymbol("WHITE_KNIGHT"));
        assertEquals('q', PieceLabel.toFenSymbol("BLACK_QUEEN"));
        assertEquals(0, PieceLabel.toFenSymbol("UNKNOWN"));
    }
}
