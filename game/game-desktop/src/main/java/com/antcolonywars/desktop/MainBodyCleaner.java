package com.antcolonywars.desktop;

import java.util.Optional;

/**
 * Empties the body of {@code main} in the player's Main.java and keeps everything else, so the commands of the
 * last run are not queued again by the next one.
 */
final class MainBodyCleaner {
    private static final String SIGNATURE = "void main(";

    private MainBodyCleaner() {
    }

    /** The source with an empty main body; empty when main cannot be found. */
    static Optional<String> clear(String source) {
        int signature = source.indexOf(SIGNATURE);
        if (signature < 0) {
            return Optional.empty();
        }
        int open = source.indexOf('{', source.indexOf(')', signature));
        int close = open < 0 ? -1 : matchingBrace(source, open);
        if (close < 0) {
            return Optional.empty();
        }
        int lineStart = source.lastIndexOf('\n', signature) + 1;
        String indent = source.substring(lineStart, signature).replaceAll("\\S.*", "");
        String newline = source.contains("\r\n") ? "\r\n" : "\n";
        return Optional.of(source.substring(0, open + 1) + newline + indent + "    " + newline + indent
                + source.substring(close));
    }

    /** Index of the brace closing the one at {@code open}, skipping strings, characters and comments. */
    private static int matchingBrace(String source, int open) {
        int depth = 0;
        for (int index = open; index < source.length(); index++) {
            char current = source.charAt(index);
            char next = index + 1 < source.length() ? source.charAt(index + 1) : '\0';
            if (current == '/' && next == '/') {
                index = source.indexOf('\n', index);
                if (index < 0) {
                    return -1;
                }
            } else if (current == '/' && next == '*') {
                index = source.indexOf("*/", index + 2) + 1;
                if (index <= 0) {
                    return -1;
                }
            } else if (current == '"' || current == '\'') {
                index = endOfLiteral(source, index, current);
                if (index < 0) {
                    return -1;
                }
            } else if (current == '{') {
                depth++;
            } else if (current == '}' && --depth == 0) {
                return index;
            }
        }
        return -1;
    }

    private static int endOfLiteral(String source, int start, char quote) {
        for (int index = start + 1; index < source.length(); index++) {
            char current = source.charAt(index);
            if (current == '\\') {
                index++;
            } else if (current == quote) {
                return index;
            }
        }
        return -1;
    }
}
