package com.stockfish.chessmind;

/**
 * Maps visual piece labels to standard chess/FEN symbols.
 * Labels must come from a verified classifier or an explicitly annotated frame.
 */
public final class PieceLabel {
    private PieceLabel() {}

    public static char toFenSymbol(String label) {
        if (label == null) return 0;
        switch (label) {
            case "WHITE_KING": return 'K';
            case "WHITE_QUEEN": return 'Q';
            case "WHITE_ROOK": return 'R';
            case "WHITE_BISHOP": return 'B';
            case "WHITE_KNIGHT": return 'N';
            case "WHITE_PAWN": return 'P';
            case "BLACK_KING": return 'k';
            case "BLACK_QUEEN": return 'q';
            case "BLACK_ROOK": return 'r';
            case "BLACK_BISHOP": return 'b';
            case "BLACK_KNIGHT": return 'n';
            case "BLACK_PAWN": return 'p';
            default: return 0;
        }
    }

    public static boolean isEmpty(String label) {
        return "EMPTY".equals(label);
    }

    public static boolean isUncertain(String label) {
        return label == null || "UNKNOWN".equals(label) || "OCCLUDED".equals(label)
                || "TRANSITION".equals(label);
    }
}
