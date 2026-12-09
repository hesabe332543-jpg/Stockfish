package com.stockfish.chessmind;

/**
 * Converts 64 verified square labels into the board-placement field of FEN.
 * Input order is a8..h8, a7..h7, ... a1..h1. It intentionally refuses
 * uncertain labels and does not invent side-to-move, castling, en-passant,
 * or move counters.
 */
public final class BoardPlacementEncoder {
    private BoardPlacementEncoder() {}

    public static String encode(String[] labels) {
        if (labels == null || labels.length != 64) return null;
        int whiteKings = 0;
        int blackKings = 0;
        StringBuilder fen = new StringBuilder(71);

        for (int row = 0; row < 8; row++) {
            int empty = 0;
            for (int col = 0; col < 8; col++) {
                String label = labels[row * 8 + col];
                if (PieceLabel.isUncertain(label)) return null;
                if (PieceLabel.isEmpty(label)) {
                    empty++;
                    continue;
                }
                char symbol = PieceLabel.toFenSymbol(label);
                if (symbol == 0) return null;
                if (symbol == 'K') whiteKings++;
                if (symbol == 'k') blackKings++;
                if (empty > 0) {
                    fen.append(empty);
                    empty = 0;
                }
                fen.append(symbol);
            }
            if (empty > 0) fen.append(empty);
            if (row < 7) fen.append('/');
        }
        if (whiteKings != 1 || blackKings != 1) return null;
        return fen.toString();
    }
}
