package com.stockfish.chessmind;

import org.junit.Test;
import static org.junit.Assert.*;

public class FenMoveApplierTest {
    private static final String START =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    @Test public void appliesDoublePawnMoveAndSetsEnPassant() {
        assertEquals(
                "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1",
                FenMoveApplier.apply(START, "e2e4"));
    }

    @Test public void appliesBlackMoveAndIncrementsFullmoveCounter() {
        String afterE4 = FenMoveApplier.apply(START, "e2e4");
        assertEquals(
                "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2",
                FenMoveApplier.apply(afterE4, "e7e5"));
    }

    @Test public void appliesKnightMoveAndIncrementsHalfmoveCounter() {
        assertEquals(
                "rnbqkbnr/pppppppp/8/8/8/5N2/PPPPPPPP/RNBQKB1R b KQkq - 1 1",
                FenMoveApplier.apply(START, "g1f3"));
    }

    @Test public void appliesCastlingAndMovesTheRook() {
        String open = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1";
        assertEquals(
                "r3k2r/8/8/8/8/8/8/R4RK1 b kq - 1 1",
                FenMoveApplier.apply(open, "e1g1"));
    }

    @Test public void appliesEnPassantCapture() {
        String before = "rnbqkbnr/ppp1pppp/8/8/3pP3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 2";
        assertEquals(
                "rnbqkbnr/ppp1pppp/8/8/8/4p3/PPPP1PPP/RNBQKBNR w KQkq - 0 3",
                FenMoveApplier.apply(before, "d4e3"));
    }

    @Test public void appliesPromotion() {
        String before = "4k3/P7/8/8/8/8/8/4K3 w - - 0 1";
        assertEquals("Q3k3/8/8/8/8/8/8/4K3 b - - 0 1",
                FenMoveApplier.apply(before, "a7a8q"));
    }

    @Test public void rejectsMoveForWrongSideOrIllegalFormat() {
        assertNull(FenMoveApplier.apply(START, "e7e5"));
        assertNull(FenMoveApplier.apply(START, "bad"));
    }

    @Test public void comparesBoardTurnAndCastlingRights() {
        String expected = FenMoveApplier.apply(START, "e2e4");
        assertTrue(FenMoveApplier.samePosition(expected,
                "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1"));
        assertFalse(FenMoveApplier.samePosition(expected, START));
    }
}
