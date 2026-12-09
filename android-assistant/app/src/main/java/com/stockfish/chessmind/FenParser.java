package com.stockfish.chessmind;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure-Java FEN extraction and syntax validation for the accessibility adapter. */
public final class FenParser {
    private static final Pattern FEN_PATTERN = Pattern.compile(
            "([rnbqkpRNBQKP1-8]+(?:/[rnbqkpRNBQKP1-8]+){7})\\s+([wb])\\s+([KQkq-]+)\\s+(-|[a-h][36])\\s+(\\d+)\\s+([1-9]\\d*)"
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
        if (fen == null) return false;
        try {
            String[] fields = fen.trim().split("\\s+");
            if (fields.length != 6 || !fields[1].matches("[wb]")) return false;
            if (!fields[2].matches("-|K?Q?k?q?")) return false;
            if (!fields[3].matches("-|[a-h][36]")) return false;
            if (!fields[4].matches("\\d+") || !fields[5].matches("[1-9]\\d*")) return false;

            String[] ranks = fields[0].split("/");
            if (ranks.length != 8) return false;
            int whiteKings = 0;
            int blackKings = 0;
            for (String rank : ranks) {
                int files = 0;
                for (int i = 0; i < rank.length(); i++) {
                    char c = rank.charAt(i);
                    if (c >= '1' && c <= '8') files += c - '0';
                    else if ("prnbqkPRNBQK".indexOf(c) >= 0) {
                        files++;
                        if (c == 'K') whiteKings++;
                        if (c == 'k') blackKings++;
                    } else return false;
                }
                if (files != 8) return false;
            }
            return whiteKings == 1 && blackKings == 1;
        } catch (Exception ignored) {
            return false;
        }
    }
}
