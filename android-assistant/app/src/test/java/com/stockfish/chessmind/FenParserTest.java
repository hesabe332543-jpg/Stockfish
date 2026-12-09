package com.stockfish.chessmind;

import org.junit.Test;
import static org.junit.Assert.*;

public class FenParserTest {
    @Test public void acceptsStandardStartingPosition() {
        assertTrue(FenParser.isValid(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"));
    }

    @Test public void extractsFenFromAccessibilityText() {
        String fen = "Chess board. Current position: "
                + "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1. White to move.";
        assertEquals("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                FenParser.extractVerifiedFen(fen));
    }

    @Test public void choosesLastFenWhenAccessibilityTextContainsHistory() {
        String start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
        String afterE4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1";
        assertEquals(afterE4, FenParser.extractVerifiedFen("History: " + start + " Current: " + afterE4));
    }

    @Test public void rejectsRankWithWrongNumberOfSquares() {
        assertFalse(FenParser.isValid(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBN w KQkq - 0 1"));
    }

    @Test public void rejectsPositionWithoutBothKings() {
        assertFalse(FenParser.isValid(
                "rnbq1bnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w - - 0 1"));
    }

    @Test public void rejectsNonFenAccessibilityText() {
        assertNull(FenParser.extractVerifiedFen("White pawn on e4. Black to move."));
    }

    @Test public void rejectsInvalidTurnAndEnPassantFields() {
        assertFalse(FenParser.isValid(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR x KQkq - 0 1"));
        assertFalse(FenParser.isValid(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq z9 0 1"));
    }
}
