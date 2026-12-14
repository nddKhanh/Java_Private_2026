package com.antcolonywars.server;

import com.antcolonywars.core.QueueTickResult;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** One match with teams played by the computer: their brains, the economy, the speed and the pause. */
final class BotMatch {
    static final Set<Integer> SPEEDS = Set.of(1, 2, 4, 8);

    private final MatchCoordinator coordinator;
    /** Token of the one player of a match without an account; null for a lobby match. */
    private final String token;
    private final Map<String, BotDifficulty> bots;
    private final BotEconomy economy;
    private final BotCollapse collapse;
    private final List<BotBrain> brains;
    /** The player or the owner paused the match. */
    private boolean paused;
    /** Nobody watches, so the match waits. */
    private boolean alone;

    BotMatch(
            MatchCoordinator coordinator, String token, Map<String, BotDifficulty> bots,
            GameProfileProperties.Vision vision, long seed
    ) {
        this.coordinator = coordinator;
        this.token = token;
        this.bots = Map.copyOf(bots);
        this.economy = new BotEconomy(coordinator, bots);
        this.collapse = new BotCollapse(coordinator);
        Random seeds = new Random(seed);
        this.brains = bots.keySet().stream().sorted()
                .map(team -> new BotBrain(coordinator, team, vision, seeds.nextLong())).toList();
        // A lobby match runs once someone watches it; a match of one player waits for Start.
        this.paused = solo();
        this.alone = true;
        apply();
    }

    String token() {
        return token;
    }

    boolean plays(String teamId) {
        return bots.containsKey(teamId);
    }

    boolean solo() {
        return token != null;
    }

    synchronized void afterTick(QueueTickResult result) {
        if (coordinator.state().winnerTeamId() != null) {
            return;
        }
        economy.afterTick(result);
        collapse.afterTick(economy.endless());
        brains.forEach(BotBrain::afterTick);
    }

    boolean setSpeed(Integer speed) {
        if (speed == null || !SPEEDS.contains(speed)) {
            return false;
        }
        coordinator.setSpeed(speed);
        return true;
    }

    synchronized void setPaused(boolean value) {
        paused = value;
        apply();
    }

    synchronized void setAlone(boolean value) {
        alone = value;
        if (value && solo()) {
            paused = true;
        }
        apply();
    }

    private void apply() {
        coordinator.setPaused(paused || alone);
    }

    synchronized View view() {
        return new View(bots, solo(), paused, collapse.on());
    }

    /** What the page shows of the match: the level of each team the computer plays, and whether it collapses. */
    record View(Map<String, BotDifficulty> bots, boolean solo, boolean paused, boolean collapse) {
    }
}
