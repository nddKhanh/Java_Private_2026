package com.antcolonywars.core;

import java.util.List;

/** Map cells as rows of characters: '.' ground, '#' blocked, '~' river; an empty list is all ground. */
public final class Terrain {
    public static final char GROUND = '.';
    public static final char BLOCKED = '#';
    public static final char RIVER = '~';

    private Terrain() {
    }

    public static char at(List<String> rows, Position position) {
        if (rows == null || position.y() < 0 || position.y() >= rows.size()) {
            return GROUND;
        }
        String row = rows.get(position.y());
        return position.x() >= 0 && position.x() < row.length() ? row.charAt(position.x()) : GROUND;
    }

    public static boolean isGround(List<String> rows, Position position) {
        return at(rows, position) == GROUND;
    }

    public static void validate(List<String> rows, int width, int height) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        if (rows.size() != height) {
            throw new IllegalArgumentException("terrain must have " + height + " rows");
        }
        for (String row : rows) {
            if (row == null || row.length() != width) {
                throw new IllegalArgumentException("Every terrain row must have " + width + " cells");
            }
            for (char cell : row.toCharArray()) {
                if (cell != GROUND && cell != BLOCKED && cell != RIVER) {
                    throw new IllegalArgumentException("Terrain cells must be '.', '#' or '~'");
                }
            }
        }
    }
}
