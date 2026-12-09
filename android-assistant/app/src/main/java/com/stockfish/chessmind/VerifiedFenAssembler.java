package com.stockfish.chessmind;

/**
 * Assembles a complete six-field FEN only when all non-visual game metadata
 * is explicitly supplied by a trusted game adapter or history tracker.
 * A still image alone cannot prove side-to-move, castling rights, en-passant,
 * or move counters, so no defaults are silently invented here.
 */
public final class VerifiedFenAssembler {
    private VerifiedFenAssembler() {}

    public static String assemble(
            RecognizedBoard board,
            String sideToMove,
            String castlingRights,
            String enPassantTarget,
            long halfmoveClock,
            long fullmoveNumber) {
        if (board == null || !validChoice(sideToMove, "w", "b")) return null;
        if (castlingRights == null || !castlingRights.matches("-|K?Q?k?q?")) return null;
        if (enPassantTarget == null || !("-".equals(enPassantTarget)
                || enPassantTarget.matches("[a-h][36]"))) return null;
        if (halfmoveClock < 0 || fullmoveNumber < 1) return null;

        String candidate = board.placementFen + " " + sideToMove + " "
                + castlingRights + " " + enPassantTarget + " "
                + halfmoveClock + " " + fullmoveNumber;
        return FenParser.isValid(candidate) ? candidate : null;
    }

ge com.stockfish.chessmind;

/**
 * Assembles a complete six-field FEN only when all non-visual game metadata
 * is explicitly supplied by a trusted game adapter or history tracker.
 * A still image alone cannot prove side-to-move, castling rights, en-passant,
 * or move counters, so no defaults are silently invented here.
 */
public final class VerifiedFenAssembler {
    private VerifiedFenAssembler() {}

    public static String assemble(
            RecognizedBoard board,
            String sideToMove,
            String castlingRights,
            String enPassantTarget,
            long halfmoveClock,
            long fullmoveNumber) {
        if (board == null || !validChoice(sideToMove, "w", "b")) return null;
        if (castlingRights == null || !castlingRights.matches("-|K?Q?k?q?")) return null;
        if (enPassantTarget == null || !("-".equals(enPassantTarget)
                || enPassantTarget.matches("[a-h][36]"))) return null;
        if (halfmoveClock < 0 || fullmoveNumber < 1) return null;

        String candidate = board.placementFen + " " + sideToMove + " "
                + castlingRights + " " + enPassantTarget + " "
                + halfmoveClock + " " + fullmoveNumber;
        return FenParser.isValid(candidate) ? candidate : null;
    }

    private static boolean validChoice(String actual, String first, String second) {
        return first.equals(actual) || second.equals(actual);
    }
}
