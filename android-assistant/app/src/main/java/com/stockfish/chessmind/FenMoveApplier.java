package com.stockfish.chessmind;

/**
 * Applies a Stockfish UCI move to a validated six-field FEN.
 * Used to verify that the game accepted the exact move sent to the screen.
 */
public final class FenMoveApplier {
    private FenMoveApplier() {}

    public static String apply(String fen, String move) {
        if (!FenParser.isValid(fen) || move == null) return null;
        String[] fields = fen.trim().split("\\s+");
        if (fields.length != 6) return null;
        String side = fields[1];
        if (!UciMoveGuard.validate(fen, move, side).allowed) return null;

        char[] board = decodePlacement(fields[0]);
        if (board == null) return null;

        String from = move.substring(0, 2);
        String to = move.substring(2, 4);
        int fromIndex = indexOf(from);
        int toIndex = indexOf(to);
        if (fromIndex < 0 || toIndex < 0) return null;

        char movingPiece = board[fromIndex];
        char capturedPiece = board[toIndex];
        boolean pawnMove = movingPiece == 'P' || movingPiece == 'p';
        boolean capture = capturedPiece != 0;

        // En-passant removes the pawn from the square it passed through, not from the target.
        if (pawnMove && from.charAt(0) != to.charAt(0)
                && capturedPiece == 0 && to.equals(fields[3])) {
            int targetRow = to.charAt(1) - '0';
            int capturedRank = targetRow + ("w".equals(side) ? -1 : 1);
            String capturedSquare = "" + to.charAt(0) + capturedRank;
            int capturedIndex = indexOf(capturedSquare);
            if (capturedIndex < 0) return null;
            char expectedPawn = "w".equals(side) ? 'p' : 'P';
            if (board[capturedIndex] != expectedPawn) return null;
            board[capturedIndex] = 0;
            capture = true;
        }

        // Move the rook as part of castling.
        if (movingPiece == 'K' && "e1".equals(from) && "g1".equals(to)) {
            moveRook(board, "h1", "f1");
        } else if (movingPiece == 'K' && "e1".equals(from) && "c1".equals(to)) {
            moveRook(board, "a1", "d1");
        } else if (movingPiece == 'k' && "e8".equals(from) && "g8".equals(to)) {
            moveRook(board, "h8", "f8");
        } else if (movingPiece == 'k' && "e8".equals(from) && "c8".equals(to)) {
            moveRook(board, "a8", "d8");
        }

        board[fromIndex] = 0;
        char placedPiece = movingPiece;
        if (move.length() == 5) {
            char promotion = move.charAt(4);
            placedPiece = "w".equals(side)
                    ? Character.toUpperCase(promotion) : promotion;
        }
        board[toIndex] = placedPiece;

        String rights = updateCastlingRights(fields[2], movingPiece, from, to, capturedPiece);
        String enPassant = "-";
        if (pawnMove && Math.abs((to.charAt(1) - '0') - (from.charAt(1) - '0')) == 2) {
            int middleRank = ((to.charAt(1) - '0') + (from.charAt(1) - '0')) / 2;
            enPassant = "" + to.charAt(0) + middleRank;
        }

        long halfmove;
        long fullmove;
        try {
            long previousHalfmove = Long.parseLong(fields[4]);
            long previousFullmove = Long.parseLong(fields[5]);
            halfmove = pawnMove || capture ? 0 : previousHalfmove + 1;
            fullmove = previousFullmove + ("b".equals(side) ? 1 : 0);
        } catch (NumberFormatException error) {
            return null;
        }

        String nextSide = "w".equals(side) ? "b" : "w";
        String result = encodePlacement(board) + " " + nextSide + " " + rights
                + " " + enPassant + " " + halfmove + " " + fullmove;
        return FenParser.isValid(result) ? result : null;
    }

    /**
     * Compares the board, side to move, and castling rights. Some games omit
     * an otherwise valid en-passant target or format move counters differently.
     */
    public static boolean samePosition(String expectedFen, String actualFen) {
        if (!FenParser.isValid(expectedFen) || !FenParser.isValid(actualFen)) return false;
        String[] expected = expectedFen.trim().split("\\s+");
        String[] actual = actualFen.trim().split("\\s+");
        return expected[0].equals(actual[0])
                && expected[1].equals(actual[1])
                && expected[2].equals(actual[2]);
    }

    private static char[] decodePlacement(String placement) {
        String[] ranks = placement.split("/", -1);
        if (ranks.length != 8) return null;
        char[] board = new char[64];
        for (int row = 0; row < 8; row++) {
            int file = 0;
            for (int i = 0; i < ranks[row].length(); i++) {
                char token = ranks[row].charAt(i);
                if (token >= '1' && token <= '8') {
                    file += token - '0';
                } else if ("prnbqkPRNBQK".indexOf(token) >= 0 && file < 8) {
                    board[row * 8 + file] = token;
                    file++;
                } else {
                    return null;
                }
                if (file > 8) return null;
            }
            if (file != 8) return null;
        }
        return board;
    }

    private static String encodePlacement(char[] board) {
        StringBuilder result = new StringBuilder(71);
        for (int row = 0; row < 8; row++) {
            int empty = 0;
            for (int file = 0; file < 8; file++) {
                char piece = board[row * 8 + file];
                if (piece == 0) {
                    empty++;
                } else {
                    if (empty > 0) result.append(empty);
                    result.append(piece);
                    empty = 0;
                }
            }
            if (empty > 0) result.append(empty);
            if (row < 7) result.append('/');
        }
        return result.toString();
    }

    private static int indexOf(String square) {
        if (square == null || !square.matches("[a-h][1-8]")) return -1;
        int file = square.charAt(0) - 'a';
        int row = 8 - (square.charAt(1) - '0');
        return row * 8 + file;
    }

    private static void moveRook(char[] board, String from, String to) {
        int fromIndex = indexOf(from);
        int toIndex = indexOf(to);
        if (fromIndex >= 0 && toIndex >= 0) {
            board[toIndex] = board[fromIndex];
            board[fromIndex] = 0;
        }
    }

    private static String updateCastlingRights(String rights, char movingPiece,
                                               String from, String to, char capturedPiece) {
        String updated = rights;
        if (movingPiece == 'K') updated = updated.replace("K", "").replace("Q", "");
        if (movingPiece == 'k') updated = updated.replace("k", "").replace("q", "");
        if (movingPiece == 'R') updated = removeRookRight(updated, from);
        if (movingPiece == 'r') updated = removeRookRight(updated, from);
        if (capturedPiece == 'R' || capturedPiece == 'r') {
            updated = removeRookRight(updated, to);
        }
        if (updated.isEmpty()) return "-";
        return updated;
    }

    private static String removeRookRight(String rights, String square) {
        if ("h1".equals(square)) rights = rights.replace("K", "");
        if ("a1".equals(square)) rights = rights.replace("Q", "");
        if ("h8".equals(square)) rights = rights.replace("k", "");
        if ("a8".equals(square)) rights = rights.replace("q", "");
        return rights;
    }
}
