package com.stockfish.chessmind;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Strict structural validation and extraction of standard six-field chess FEN. */
public final class FenParser {
    private static final Pattern FEN_PATTERN = Pattern.compile(
            "([rnbqkpRNBQKP1-8]+(?:/[rnbqkpRNBQKP1-8]+){7})\\\\s+([wb])\\\\s+([KQkq-]+)\\\\s+(-|[a-h][36])\\\\s+(\\\\d+)\\\\s+([1-9]\\\\d*)"
    );

    private FenParser() {}

    public static String extractVerifiedFen(CharSequence source) {
        if (source == null) return null;
        Matcher matcher = FEN_PATTERN.matcher(source);
        String latestValidFen = null;
        while (matcher.find()) {
            String candidate = matcher.group();
            if (isValid(candidate)) latestValidFen = candidate;
        }
        return latestValidFen;
    }

    public static boolean isValid(String fen) {
        return parse(fen) != null;
    }

    /** Returns the piece symbol at an algebraic square, or 0 for an empty/invalid square. */
    public static char getPieceAt(String fen, String square) {
        Position position = parse(fen);
        if (position == null || square == null || !square.matches("[a-h][1-8]")) return 0;
        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '0';
        return position.board[(8 - rank) * 8 + file];
    }

    public static boolean isWhitePiece(char piece) {
        return piece >= 'A' && piece <= 'Z' && "KQRBNP".indexOf(piece) >= 0;
    }

    public static boolean isBlackPiece(char piece) {
        return piece >= 'a' && piece <= 'z' && "kqrbnp".indexOf(piece) >= 0;
    }

    private static Position parse(String fen) {
        if (fen == null) return null;
        try {
            String trimmed = fen.trim();
            String[] fields = trimmed.split("\\\\s+");
            if (fields.length != 6 || !fields[1].matches("[wb]")) return null;
            if (!isValidCastlingField(fields[2])) return null;
            if (!fields[3].matches("-|[a-h][36]")) return null;
            long halfmove = Long.parseLong(fields[4]);
            long fullmove = Long.parseLong(fields[5]);
            if (halfmove < 0 || fullmove < 1) return null;

            char[] board = parseBoard(fields[0]);
            if (board == null) return null;
            if (!validateMaterialAndKings(board)) return null;
            if (!validateCastling(board, fields[2])) return null;
            if (!validateEnPassant(board, fields[1], fields[3])) return null;

            return new Position(board, fields[1], fields[2], fields[3]);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static char[] parseBoard(String placement) {
        String[] ranks = placement.split("/", -1);
        if (ranks.length != 8) return null;
        char[] board = new char[64];
        for (int row = 0; row < 8; row++) {
            String rank = ranks[row];
            int file = 0;
            boolean previousWasDigit = false;
            for (int i = 0; i < rank.length(); i++) {
                char symbol = rank.charAt(i);
                if (symbol >= '1' && symbol <= '8') {
                    if (previousWasDigit) return null;
                    file += symbol - '0';
                    previousWasDigit = true;
                } else if ("prnbqkPRNBQK".indexOf(symbol) >= 0) {
                    if (file >= 8) return null;
                    board[row * 8 + file] = symbol;
                    file++;
                    previousWasDigit = false;
                } else {
                    return null;
                }
                if (file > 8) return null;
            }
            if (file != 8) return null;
        }
        return board;
    }

    private static boolean validateMaterialAndKings(char[] board) {
        int whiteKings = 0, blackKings = 0;
        int whitePieces = 0, blackPieces = 0;
        int whitePawns = 0, blackPawns = 0;
        int whiteKingSquare = -1, blackKingSquare = -1;

        for (int index = 0; index < board.length; index++) {
            char piece = board[index];
            if (piece == 0) continue;
            if (isWhitePiece(piece)) {
                whitePieces++;
                if (piece == 'P') {
                    whitePawns++;
                    if (index < 8 || index >= 56) return false;
                }
                if (piece == 'K') { whiteKings++; whiteKingSquare = index; }
            } else if (isBlackPiece(piece)) {
                blackPieces++;
                if (piece == 'p') {
                    blackPawns++;
                    if (index < 8 || index >= 56) return false;
                }
                if (piece == 'k') { blackKings++; blackKingSquare = index; }
            } else return false;
        }

        if (whiteKings != 1 || blackKings != 1) return false;
        if (whitePieces > 16 || blackPieces > 16 || whitePawns > 8 || blackPawns > 8) return false;
        int fileDistance = Math.abs((whiteKingSquare % 8) - (blackKingSquare % 8));
        int rankDistance = Math.abs((whiteKingSquare / 8) - (blackKingSquare / 8));
        return fileDistance > 1 || rankDistance > 1;
    }

    private static boolean isValidCastlingField(String field) {
        if ("-".equals(field)) return true;
        if (field == null || field.isEmpty()) return false;
        boolean k = false, q = false, K = false, Q = false;
        for (int i = 0; i < field.length(); i++) {
            switch (field.charAt(i)) {
                case 'K': if (K) return false; K = true; break;
                case 'Q': if (Q) return false; Q = true; break;
                case 'k': if (k) return false; k = true; break;
                case 'q': if (q) return false; q = true; break;
                default: return false;
            }
        }
        return true;
    }

    private static boolean validateCastling(char[] board, String rights) {
        if ("-".equals(rights)) return true;
        if (rights.indexOf('K') >= 0 && (board[60] != 'K' || board[63] != 'R')) return false;
        if (rights.indexOf('Q') >= 0 && (board[60] != 'K' || board[56] != 'R')) return false;
        if (rights.indexOf('k') >= 0 && (board[4] != 'k' || board[7] != 'r')) return false;
        if (rights.indexOf('q') >= 0 && (board[4] != 'k' || board[0] != 'r')) return false;
        return true;
    }

    private static boolean validateEnPassant(char[] board, String sideToMove, String target) {
        if ("-".equals(target)) return true;
        int file = target.charAt(0) - 'a';
        int rank = target.charAt(1) - '0';
        int targetIndex = (8 - rank) * 8 + file;
        if (board[targetIndex] != 0) return false;

        if (rank == 3) {
            // White just advanced to rank 4; Black must now be to move.
            if (!"b".equals(sideToMove)) return false;
            int pawnIndex = (8 - 4) * 8 + file;
            int originIndex = (8 - 2) * 8 + file;
            return board[pawnIndex] == 'P' && board[originIndex] == 0;
        }
        if (rank == 6) {
            // Black just advanced to rank 5; White must now be to move.
            if (!"w".equals(sideToMove)) return false;
            int pawnIndex = (8 - 5) * 8 + file;
            int originIndex = (8 - 7) * 8 + file;
            return board[pawnIndex] == 'p' && board[originIndex] == 0;
        }
        return false;
    }

    private static final class Position {
        final char[] board;
        final String sideToMove;
        final String castling;
        final String enPassant;

        Position(char[] board, String sideToMove, String castling, String enPassant) {
            this.board = board;
            this.sideToMove = sideToMove;
            this.castling = castling;
            this.enPassant = enPassant;
        }
    }
}
