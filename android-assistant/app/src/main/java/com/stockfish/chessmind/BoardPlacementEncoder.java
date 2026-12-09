package com.stockfish.chessmind;

/**
 * Converts 64 verified square labels into the board-placement field of FEN.
 * Input order is a8..h8, a7..h7, ... a1..h1. It refuses uncertain labels,
 * impossible material counts, pawns on promotion ranks, and adjacent kings.
 * It does not invent side-to-move, castling, en-passant, or move counters.
 */
public final class BoardPlacementEncoder {
    private BoardPlacementEncoder() {}

    public static String encode(String[] labels) {
        if (labels == null || labels.length != 64) return null;
        int whiteKings = 0, blackKings = 0;
        int whitePieces = 0, blackPieces = 0;
        int whitePawns = 0, blackPawns = 0;
        int whiteKingSquare = -1, blackKingSquare = -1;
        StringBuilder fen = new StringBuilder(71);

        for (int row = 0; row < 8; row++) {
            int empty = 0;
            for (int col = 0; col < 8; col++) {
                int index = row * 8 + col;
                String label = labels[index];
                if (PieceLabel.isUncertain(label)) return null;
                if (PieceLabel.isEmpty(label)) {
                    empty++;
                    continue;
                }
                char symbol = PieceLabel.toFenSymbol(label);
                if (symbol == 0) return null;

                if (symbol >= 'A' && symbol <= 'Z') {
                    whitePieces++;
                    if (symbol == 'P') {
                        whitePawns++;
                        if (row == 0 || row == 7) return null;
                    }
                    if (symbol == 'K') {
                        whiteKings++;
                        whiteKingSquare = index;
                    }
                } else {
                    blackPieces++;
                    if (symbol == 'p') {
                        blackPawns++;
                        if (row == 0 || row == 7) return null;
                    }
                    if (symbol == 'k') {
                        blackKings++;
                        blackKingSquare = index;
                    }
                }

                if (empty > 0) {
                    fen.append(empty);
                    empty = 0;
                }
                fen.append(symbol);
            }
            if (empty > 0) fen.append(empty);
            if (row < 7) fen.append('/');
        }

        if (whiteKings != 1 || blackKings != 1
                || whitePieces > 16 || blackPieces > 16
                || whitePawns > 8 || blackPawns > 8) return null;

        int fileDistance = Math.abs((whiteKingSquare % 8) - (blackKingSquare % 8));
        int rankDistance = Math.abs((whiteKingSquare / 8) - (blackKingSquare / 8));
        if (fileDistance <= 1 && rankDistance <= 1) return null;
        return fen.toString();
    }
}
