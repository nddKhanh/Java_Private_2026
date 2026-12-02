package com.antcolonywars.server;

/**
 * How hard the computer player is. Every level plays the same way, pays the same prices and sees by the same
 * torchlight; the lower ones lose a share of what they harvest, and the share grows as the match goes on.
 * firstLoss, lastLoss: percent lost at the start and from LOSS_TICKS on;
 * endlessIncome: each resource gained per tick once the mines are spent, 0 for a full stock.
 */
enum BotDifficulty {
    EASY(25, 70, 2),
    NORMAL(10, 40, 4),
    HARD(0, 0, 0);

    private static final int LOSS_TICKS = 2_400;

    private final int firstLoss;
    private final int lastLoss;
    final int endlessIncome;

    BotDifficulty(int firstLoss, int lastLoss, int endlessIncome) {
        this.firstLoss = firstLoss;
        this.lastLoss = lastLoss;
        this.endlessIncome = endlessIncome;
    }

    /** Percent of a harvest lost at that tick. */
    int lossAt(long tick) {
        return firstLoss + (int) ((lastLoss - firstLoss) * Math.min(tick, LOSS_TICKS) / LOSS_TICKS);
    }

    /** NORMAL for a missing or unknown name. */
    static BotDifficulty of(String name) {
        for (BotDifficulty difficulty : values()) {
            if (difficulty.name().equalsIgnoreCase(name)) {
                return difficulty;
            }
        }
        return NORMAL;
    }
}
