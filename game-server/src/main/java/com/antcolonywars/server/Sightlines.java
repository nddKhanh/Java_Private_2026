package com.antcolonywars.server;

import com.antcolonywars.core.Building;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.Headquarters;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.Terrain;

/**
 * Which cells light reaches past what stands in its way. Blocked terrain and every standing building and
 * headquarters stop light, whoever owns them and finished or not; bridges, mines, units, rivers and resources do not.
 * The web page computes the same thing in vision.ts, and both sides are checked against light-cases.json.
 */
final class Sightlines {
    private Sightlines() {
    }

    /** blocked[y][x] is true when light cannot pass through the cell. */
    static boolean[][] blockers(MatchState state) {
        int width = state.mapWidth();
        int height = state.mapHeight();
        boolean[][] blocked = new boolean[height][width];
        if (state.terrain() != null && !state.terrain().isEmpty()) {
            for (int y = 0; y < height; y++) {
                String row = state.terrain().get(y);
                for (int x = 0; x < width; x++) {
                    blocked[y][x] = row.charAt(x) == Terrain.BLOCKED;
                }
            }
        }
        for (Building building : state.buildings()) {
            if (building.hp() > 0 && building.type() != BuildingType.BRIDGE && building.type() != BuildingType.MINE
                    && building.type() != BuildingType.TORCH) {
                mark(blocked, building.position().x(), building.position().y());
            }
        }
        for (Headquarters hq : state.headquarters()) {
            if (hq.hp() > 0) {
                mark(blocked, hq.position().x(), hq.position().y());
            }
        }
        return blocked;
    }

    /**
     * Lights every cell within radius of the footprint (measured from its nearest cell) that some footprint cell
     * has a clear line to. A blocking cell is lit itself when the line reaches it; only what lies behind it stays dark.
     */
    static void light(boolean[][] lit, boolean[][] blocked, int x, int y, int width, int height, int radius) {
        if (radius <= 0) {
            return;
        }
        int right = x + width - 1;
        int bottom = y + height - 1;
        for (int cy = Math.max(0, y - radius); cy <= Math.min(lit.length - 1, bottom + radius); cy++) {
            int dy = Math.max(0, Math.max(y - cy, cy - bottom));
            for (int cx = Math.max(0, x - radius); cx <= Math.min(lit[cy].length - 1, right + radius); cx++) {
                int dx = Math.max(0, Math.max(x - cx, cx - right));
                if (lit[cy][cx] || dx * dx + dy * dy > radius * radius) {
                    continue;
                }
                reach:
                for (int fy = y; fy <= bottom; fy++) {
                    for (int fx = x; fx <= right; fx++) {
                        if (clear(blocked, fx, fy, cx, cy)) {
                            lit[cy][cx] = true;
                            break reach;
                        }
                    }
                }
            }
        }
    }

    /**
     * True when the straight line between the centers of two cells crosses no blocking cell between them.
     * A line through the exact corner of four cells is stopped only when both cells beside that corner block,
     * so light never slips through a diagonal gap. The same cells are crossed whichever end the line starts from,
     * so A reaches B exactly when B reaches A.
     */
    static boolean clear(boolean[][] blocked, int fromX, int fromY, int toX, int toY) {
        int dx = Math.abs(toX - fromX);
        int dy = Math.abs(toY - fromY);
        int stepX = Integer.signum(toX - fromX);
        int stepY = Integer.signum(toY - fromY);
        int x = fromX;
        int y = fromY;
        int ix = 0;
        int iy = 0;
        while (ix < dx || iy < dy) {
            // Compare where the line next crosses a column edge with where it next crosses a row edge.
            long colEdge = (long) (1 + 2 * ix) * dy;
            long rowEdge = (long) (1 + 2 * iy) * dx;
            if (colEdge == rowEdge) {
                if (blocks(blocked, x + stepX, y) && blocks(blocked, x, y + stepY)) {
                    return false;
                }
                x += stepX;
                y += stepY;
                ix++;
                iy++;
            } else if (colEdge < rowEdge) {
                x += stepX;
                ix++;
            } else {
                y += stepY;
                iy++;
            }
            if ((x != toX || y != toY) && blocks(blocked, x, y)) {
                return false;
            }
        }
        return true;
    }

    private static boolean blocks(boolean[][] blocked, int x, int y) {
        return y < 0 || y >= blocked.length || x < 0 || x >= blocked[y].length || blocked[y][x];
    }

    private static void mark(boolean[][] blocked, int x, int y) {
        if (y >= 0 && y < blocked.length && x >= 0 && x < blocked[y].length) {
            blocked[y][x] = true;
        }
    }
}
