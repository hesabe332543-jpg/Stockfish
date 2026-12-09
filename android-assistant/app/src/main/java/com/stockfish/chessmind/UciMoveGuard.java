package com.stockfish.chessmind;

/**
 * Last-mile safety checks before an engine move is translated into screen taps.
 * Stockfish remains responsible for full chess legality; this class verifies
 * the returned coordinates, side, source piece, destination, pawns and castling.
 */
public final class UciMoveGuard {
    private UciMoveGuard() {}

    public static Result validate(String fen, String move, String expectedSide) {
        if (!FenParser.isValid(fen)) return reject("وضعية الشطرنج غير صالحة.");
        if (!"w".equals(expectedSide) && !"b".equals(expectedSide)) {
            return reject("لون اللعب غير محدد.");
        }

        String[] fields = fen.trim().split("\\s+");
        if (!expectedSide.equals(fields[1])) return reject("ليس دور اللون الذي اختاره المستخدم.");

        if (move == null || !move.matches("[a-h][1-8][a-h][1-8][qrbn]?")) {
            return reject("صيغة النقلة غير مفهومة.");
        }

        String from = move.substring(0, 2);
        String to = move.substring(2, 4);
        if (from.equals(to)) return reject("مربع البداية والوجهة متطابقان.");

        char piece = FenParser.getPieceAt(fen, from);
        char target = FenParser.getPieceAt(fen, to);
        if (piece == 0) return reject("مربع البداية فارغ.");
        if ("w".equals(expectedSide) && !FenParser.isWhitePiece(piece)) {
            return reject("القطعة في مربع البداية ليست بيضاء.");
        }
        if ("b".equals(expectedSide) && !FenParser.isBlackPiece(piece)) {
            return reject("القطعة في مربع البداية ليست سوداء.");
        }
        if (target != 0 && sameColor(piece, target)) return reject("الوجهة مشغولة بقطعة من اللون نفسه.");
        if (target == 'K' || target == 'k') return reject("لا يجوز أخذ الملك.");

        boolean pawn = piece == 'P' || piece == 'p';
        boolean king = piece == 'K' || piece == 'k';
        char promotion = move.length() == 5 ? move.charAt(4) : 0;
        int fromFile = from.charAt(0) - 'a';
        int toFile = to.charAt(0) - 'a';
        int fromRank = from.charAt(1) - '0';
        int toRank = to.charAt(1) - '0';

        if (promotion != 0) {
            if (!pawn || "qrbn".indexOf(promotion) < 0) {
                return reject("رمز الترقية غير صالح لهذه القطعة.");
            }
            boolean lastRank = "w".equals(expectedSide) ? toRank == 8 : toRank == 1;
            if (!lastRank) return reject("الترقية لا تصل إلى الصف الأخير.");
        } else if (pawn && (toRank == 1 || toRank == 8)) {
            return reject("يجب تحديد نوع القطعة عند ترقية الجندي.");
        }

        if (king && Math.abs(toFile - fromFile) == 2) {
            return validateCastling(fen, fields[2], piece, from, to, target);
        }

        if (pawn) {
            Result pawnResult = validatePawnMove(fen, fields[3], expectedSide,
                    from, to, target, fromFile, toFile, fromRank, toRank);
            if (!pawnResult.allowed) return pawnResult;
        } else if (promotion != 0) {
            return reject("الترقية لا تكون إلا للجندي.");
        }

        return allow();
    }

    private static Result validateCastling(String fen, String rights, char king,
                                            String from, String to, char target) {
        boolean white = king == 'K';
        String expectedFrom = white ? "e1" : "e8";
        if (!expectedFrom.equals(from)) return reject("مربع بداية التبييت غير صحيح.");

        String right;
        String rookFrom;
        String betweenA;
        String betweenB;
        if ("g1".equals(to) && white) {
            right = "K"; rookFrom = "h1"; betweenA = "f1"; betweenB = "g1";
        } else if ("c1".equals(to) && white) {
            right = "Q"; rookFrom = "a1"; betweenA = "d1"; betweenB = "c1";
        } else if ("g8".equals(to) && !white) {
            right = "k"; rookFrom = "h8"; betweenA = "f8"; betweenB = "g8";
        } else if ("c8".equals(to) && !white) {
            right = "q"; rookFrom = "a8"; betweenA = "d8"; betweenB = "c8";
        } else {
            return reject("وجهة التبييت غير صحيحة.");
        }

        if (rights.indexOf(right) < 0) return reject("حق التبييت غير موجود في الوضعية.");
        char rook = FenParser.getPieceAt(fen, rookFrom);
        if (rook != (white ? 'R' : 'r')) return reject("القلعة المطلوبة للتبييت غير موجودة.");
        String rookPath = ("Q".equals(right) || "q".equals(right))
                ? (white ? "b1" : "b8") : null;
        if (FenParser.getPieceAt(fen, betweenA) != 0
                || FenParser.getPieceAt(fen, betweenB) != 0 || target != 0
                || (rookPath != null && FenParser.getPieceAt(fen, rookPath) != 0)) {
            return reject("مربعات التبييت ليست فارغة.");
        }
        return allow();
    }

    private static Result validatePawnMove(String fen, String enPassant, String side,
                                            String from, String to, char target,
                                            int fromFile, int toFile, int fromRank, int toRank) {
        int direction = "w".equals(side) ? 1 : -1;
        int rankDelta = toRank - fromRank;
        int fileDelta = Math.abs(toFile - fromFile);

        if (fileDelta == 0) {
            if (target != 0) return reject("الجندي لا يأخذ قطعة أمامه.");
            if (rankDelta == direction) return allow();
            int homeRank = "w".equals(side) ? 2 : 7;
            int middleRank = fromRank + direction;
            if (fromRank == homeRank && rankDelta == 2 * direction) {
                if (FenParser.getPieceAt(fen,
                        "" + (char) ('a' + fromFile) + middleRank) == 0) return allow();
            }
            return reject("حركة الجندي المستقيمة غير صحيحة.");
        }

        if (fileDelta != 1 || rankDelta != direction) {
            return reject("اتجاه حركة الجندي غير صحيح.");
        }
        if (target != 0) return allow();

        if (to.equals(enPassant)) {
            int capturedRank = toRank - direction;
            String capturedSquare = "" + (char) ('a' + toFile) + capturedRank;
            char captured = FenParser.getPieceAt(fen, capturedSquare);
            if (captured == ("w".equals(side) ? 'p' : 'P')) return allow();
        }
        return reject("الجندي لا يستطيع التحرك قطرياً إلى مربع فارغ إلا بالأخذ بالتجاوز.");
    }

    private static boolean sameColor(char a, char b) {
        return (FenParser.isWhitePiece(a) && FenParser.isWhitePiece(b))
                || (FenParser.isBlackPiece(a) && FenParser.isBlackPiece(b));
    }

    private static Result allow() {
        return new Result(true, "النقلة اجتازت فحوص السلامة الأساسية.");
    }

    private static Result reject(String reason) {
        return new Result(false, reason);
    }

    public static final class Result {
        public final boolean allowed;
        public final String reason;

        private Result(boolean allowed, String reason) {
            this.allowed = allowed;
            this.reason = reason;
        }
    }
}
