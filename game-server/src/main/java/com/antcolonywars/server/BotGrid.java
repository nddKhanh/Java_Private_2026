package com.antcolonywars.server;

import com.antcolonywars.core.Position;

import java.util.Arrays;
import java.util.Collection;
import java.util.PriorityQueue;

/** The map as the bot knows it, one entry per cell row by row, with the walking distances it plans by. */
final class BotGrid {
    static final int FAR = 1_000_000;

    final int width;
    final int height;
    /** Cells nothing walks on: rock walls and the bot's own buildings and mines. */
    final boolean[] solid;
    final boolean[] river;
    final boolean[] rock;
    final boolean[] ore;
    final boolean[] enemyBuilding;
    /** Cells with a torch: walked through, but nothing else is built there. */
    final boolean[] taken;
    /** Extra cost of cells near bosses, enemy towers and enemy fighters, for workers. */
    final int[] danger;
    /** Cells a unit stands on now. */
    final boolean[] unit;

    BotGrid(int width, int height) {
        this.width = width;
        this.height = height;
        int cells = width * height;
        solid = new boolean[cells];
        river = new boolean[cells];
        rock = new boolean[cells];
        ore = new boolean[cells];
        enemyBuilding = new boolean[cells];
        taken = new boolean[cells];
        danger = new int[cells];
        unit = new boolean[cells];
    }

    boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    int index(int x, int y) {
        return y * width + x;
    }

    int index(Position cell) {
        return cell.y() * width + cell.x();
    }

    Position cell(int index) {
        return new Position(index % width, index / width);
    }

    /** Open ground with nothing on it, units aside. */
    boolean free(int x, int y) {
        if (!inside(x, y)) {
            return false;
        }
        int at = index(x, y);
        return !solid[at] && !river[at] && !rock[at] && !ore[at] && !enemyBuilding[at] && !taken[at];
    }

    /** Cost of entering one cell, or -1 when the walker cannot: workers dig, bridge and cross mines of ore. */
    private int cost(int x, int y, boolean worker, boolean breaksRocks) {
        if (!inside(x, y)) {
            return -1;
        }
        int at = index(x, y);
        if (solid[at] || enemyBuilding[at] && worker) {
            return -1;
        }
        int cost = 1;
        if (river[at]) {
            if (!worker) {
                return -1;
            }
            cost += 45;
        }
        if (rock[at]) {
            if (!worker && !breaksRocks) {
                return -1;
            }
            cost += 6;
        }
        if (enemyBuilding[at]) {
            cost += 10;
        }
        return cost + (worker ? danger[at] : 0);
    }

    private int bodyCost(int x, int y, int body, boolean worker, boolean breaksRocks) {
        int total = 0;
        for (int dy = 0; dy < body; dy++) {
            for (int dx = 0; dx < body; dx++) {
                int cost = cost(x + dx, y + dy, worker, breaksRocks);
                if (cost < 0) {
                    return -1;
                }
                total = Math.max(total, cost);
            }
        }
        return total;
    }

    /** True when a body may stand there as far as the ground goes, units aside. */
    boolean standable(int x, int y, int body, boolean worker) {
        for (int dy = 0; dy < body; dy++) {
            for (int dx = 0; dx < body; dx++) {
                int at = inside(x + dx, y + dy) ? index(x + dx, y + dy) : -1;
                if (at < 0 || solid[at] || river[at] || rock[at] || enemyBuilding[at]) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Walking cost from every cell to the nearest goal, FAR where there is no way; goals themselves may be solid. */
    int[] field(Collection<Position> goals, int body, boolean worker) {
        int[] best = new int[width * height];
        Arrays.fill(best, FAR);
        PriorityQueue<long[]> queue = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        for (Position goal : goals) {
            for (int dy = 1 - body; dy <= 0; dy++) {
                for (int dx = 1 - body; dx <= 0; dx++) {
                    int x = goal.x() + dx;
                    int y = goal.y() + dy;
                    if (inside(x, y) && best[index(x, y)] != 0) {
                        best[index(x, y)] = 0;
                        queue.add(new long[]{0, index(x, y)});
                    }
                }
            }
        }
        while (!queue.isEmpty()) {
            long[] top = queue.poll();
            int at = (int) top[1];
            if (top[0] > best[at]) {
                continue;
            }
            int x = at % width;
            int y = at / width;
            for (int side = 0; side < 4; side++) {
                int nx = x + (side == 1 ? 1 : side == 3 ? -1 : 0);
                int ny = y + (side == 2 ? 1 : side == 0 ? -1 : 0);
                int cost = bodyCost(nx, ny, body, worker, body > 1);
                if (cost < 0) {
                    continue;
                }
                int next = index(nx, ny);
                if (best[at] + cost < best[next]) {
                    best[next] = best[at] + cost;
                    queue.add(new long[]{best[next], next});
                }
            }
        }
        return best;
    }

    /** True when a building there leaves the open cells around it joined to each other. */
    boolean leavesWayAround(int x, int y) {
        int[][] ring = {{-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}};
        int changes = 0;
        for (int i = 0; i < ring.length; i++) {
            boolean here = free(x + ring[i][0], y + ring[i][1]);
            int[] after = ring[(i + 1) % ring.length];
            if (here != free(x + after[0], y + after[1])) {
                changes++;
            }
        }
        return changes <= 2;
    }
}
