package com.stockfish.chessmind;

import org.junit.Test;
import static org.junit.Assert.*;

public class UciMoveGuardTest {
    private static final String START =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    @Test public void acceptsBasicPawnMovesForSideToMove() {
        assertTrue(UciMoveGuard.validate(START, "e2e4", "w").allowed);
        assertTrue(UciMoveGuard.validate(START, "d2d3", "w").allowed);
    }

    @Test public void refusesWrongSideAndEmptySource() {
        assertFalse(UciMoveGuard.validate(START, "e7e5", "w").allowed);
        assertFalse(UciMoveGuard.validate(START, "e3e4", "w").allowed);
    }

    @Test public void refusesImpossiblePawnAdvanceAndOwnPieceTarget() {
        assertFalse(UciMoveGuard.validate(START, "e2e5", "w").allowed);
        assertFalse(UciMoveGuard.validate(START, "e2e1", "w").allowed);
    }

    @Test public void acceptsKingsideCastlingWhenPathAndRightsAreClear() {
        String open = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1";
        assertTrue(UciMoveGuard.validate(open, "e1g1", "w").allowed);
        assertTrue(UciMoveGuard.validate(open, "e1c1", "w").allowed);
    }

    @Test public void refusesCastlingWhenRookPathIsBlocked() {
        String blockedQueenSide =
                "r3k2r/8/8/8/8/8/8/RN2K2R w KQkq - 0 1";
        assertFalse(UciMoveGuard.validate(blockedQueenSide, "e1c1", "w").allowed);
    }

    @Test public void acceptsValidEnPassantAndRejectsInvalidCapture() {
        String afterE4WithBlackPawn =
                "rnbqkbnr/ppp1pppp/8/8/3pP3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 2";
        assertTrue(UciMoveGuard.validate(afterE4WithBlackPawn, "d4e3", "b").allowed);
        assertFalse(UciMoveGuard.validate(afterE4WithBlackPawn, "e7e5", "w").allowed);
    }

    @Test public void refusesPromotionWithoutPieceChoice() {
        String promote = "4k3/P7/8/8/8/8/8/4K3 w - - 0 1";
        assertFalse(UciMoveGuard.validate(promote, "a7a8", "w").allowed);
        assertTrue(UciMoveGuard.validate(promote, "a7a8q", "w").allowed);
    }
}
