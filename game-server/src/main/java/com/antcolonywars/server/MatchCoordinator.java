package com.antcolonywars.server;

import com.antcolonywars.core.ActionCommand;
import com.antcolonywars.core.CommandRejection;
import com.antcolonywars.core.CommandQueue;
import com.antcolonywars.core.GameEvent;
import com.antcolonywars.core.GameSession;
import com.antcolonywars.core.MatchSetup;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.MatchStatus;
import com.antcolonywars.core.QueueTickResult;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/** Owns one match: its state, the command queue of every bot and the persistence of each tick. */
public final class MatchCoordinator {
    /** Base ticks of the scheduler per second; a match at speed n runs n of them each second. */
    public static final int MAX_SPEED = 8;
    /** Latest events and failed commands kept for viewers who connect later. */
    static final int LOG_HISTORY = 50;

    private GameSession session;
    private int speed;
    private int speedBudget;
    /** A paused match runs no ticks: between tutorial steps, or when the player of a bot match asks. */
    private boolean paused;
    private CommandQueue queue;
    private final MatchSetup setup;
    private final MatchPersistence persistence;
    /** Cells each faction has lit at least once, row by row; kept in memory only. */
    private final Map<String, java.util.BitSet> seenCells = new java.util.HashMap<>();
    private final Deque<GameEvent> recentEvents = new ArrayDeque<>();
    private final Deque<CommandRejection> recentRejections = new ArrayDeque<>();

    public MatchCoordinator(MatchSetup setup) {
        this(setup, new GameProfileProperties.Limits(250), Clock.systemUTC());
    }

    public MatchCoordinator(MatchSetup setup, GameProfileProperties.Limits limits) {
        this(setup, limits, Clock.systemUTC());
    }

    MatchCoordinator(MatchSetup setup, GameProfileProperties.Limits limits, Clock clock) {
        this(setup, null, limits, clock, MatchPersistence.none());
    }

    MatchCoordinator(
            MatchSetup setup,
            MatchState restoredState,
            GameProfileProperties.Limits limits,
            Clock clock,
            MatchPersistence persistence
    ) {
        this.setup = setup;
        session = new GameSession(setup, restoredState);
        queue = new CommandQueue(setup.rules().commands().maxPerBot());
        this.persistence = persistence;
        speed = Math.clamp(Math.round(1000f / limits.tickMillis()), 1, MAX_SPEED);
        // The first base tick is due, so a new match does not wait before its first step.
        speedBudget = MAX_SPEED - speed;
        persistence.save(session.state(), null);
    }

    /** Commands each bot runs per second. */
    public synchronized int speed() {
        return speed;
    }

    public synchronized void setSpeed(int speed) {
        if (speed < 1 || speed > MAX_SPEED) {
            throw new IllegalArgumentException("Speed must be between 1 and " + MAX_SPEED);
        }
        this.speed = speed;
    }

    /** Called on every base tick; true when this match should advance now. */
    public synchronized boolean dueForTick() {
        if (paused) {
            return false;
        }
        speedBudget += speed;
        if (speedBudget < MAX_SPEED) {
            return false;
        }
        speedBudget -= MAX_SPEED;
        return true;
    }

    /** Appends a team's batch to the queues of its bots; returns the subjects whose share was refused. */
    public synchronized EnqueueResult enqueue(String teamId, String batchId, List<? extends ActionCommand> commands) {
        if (session.state().status() == MatchStatus.FINISHED) {
            return new EnqueueResult(0, commands.stream().map(CommandQueue::subjectOf).distinct().toList(), true);
        }
        List<String> refused = queue.enqueue(batchId, teamId, commands);
        long queued = commands.stream().filter(command -> !refused.contains(CommandQueue.subjectOf(command))).count();
        return new EnqueueResult((int) queued, refused, false);
    }

    public synchronized int clearQueue(String teamId, String subjectId) {
        return queue.clear(teamId, subjectId);
    }

    /** Drops every queued command of a team. */
    public synchronized void clearQueues(String teamId) {
        List.copyOf(queue.pendingFor(teamId).keySet()).forEach(subject -> queue.clear(teamId, subject));
    }

    public synchronized Map<String, List<ActionCommand>> pendingCommands(String teamId) {
        return queue.pendingFor(teamId);
    }

    public synchronized MatchState state() {
        return session.state();
    }

    /** Runs one tick on copies and keeps them only after the tick's events are persisted. */
    public synchronized QueueTickResult advanceTick() {
        GameSession candidate = new GameSession(setup, session.state());
        CommandQueue candidateQueue = queue.copy();
        QueueTickResult result = candidate.advanceTick(candidateQueue);
        if (!result.events().isEmpty()) {
            persistence.saveBatch(result.state(), result.events());
        }
        session = candidate;
        queue = candidateQueue;
        remember(recentEvents, result.events());
        remember(recentRejections, result.rejections());
        return result;
    }

    /** Adds the cells a faction lights now to the ones it has seen; returns a copy of all of them. */
    public synchronized java.util.BitSet see(String factionId, boolean[][] lit) {
        java.util.BitSet seen = seenCells.computeIfAbsent(factionId, key -> new java.util.BitSet());
        for (int y = 0; y < lit.length; y++) {
            for (int x = 0; x < lit[y].length; x++) {
                if (lit[y][x]) {
                    seen.set(y * lit[y].length + x);
                }
            }
        }
        return (java.util.BitSet) seen.clone();
    }

    /** What the command log of a viewer who connects now starts with, oldest first. */
    public synchronized Log recentLog() {
        return new Log(List.copyOf(recentEvents), List.copyOf(recentRejections));
    }

    private static <T> void remember(Deque<T> kept, List<T> added) {
        added.forEach(kept::addLast);
        while (kept.size() > LOG_HISTORY) {
            kept.removeFirst();
        }
    }

    public synchronized boolean paused() {
        return paused;
    }

    public synchronized void setPaused(boolean paused) {
        this.paused = paused;
    }

    /** State and queues to come back to, such as at the start of a tutorial step. */
    public synchronized Checkpoint checkpoint() {
        return new Checkpoint(session.state(), queue.copy());
    }

    public synchronized void restore(Checkpoint checkpoint) {
        session = new GameSession(setup, checkpoint.state());
        queue = checkpoint.queue().copy();
    }

    /** Replaces the state outside a tick, such as when the tutorial opens more of the map. */
    public synchronized void updateState(java.util.function.UnaryOperator<MatchState> change) {
        session = new GameSession(setup, change.apply(session.state()));
    }

    /** True when none of the given bots has a queued command or is still busy with its last one. */
    public synchronized boolean idle(String teamId, java.util.Collection<String> subjectIds) {
        Map<String, List<ActionCommand>> pending = queue.pendingFor(teamId);
        return subjectIds.stream().noneMatch(id -> pending.containsKey(id) || queue.isBusy(id));
    }

    /** The given bots that have no queued command and are not busy with their last one. */
    public synchronized java.util.Set<String> idleSubjects(String teamId, java.util.Collection<String> subjectIds) {
        Map<String, List<ActionCommand>> pending = queue.pendingFor(teamId);
        return subjectIds.stream().filter(id -> !pending.containsKey(id) && !queue.isBusy(id))
                .collect(java.util.stream.Collectors.toSet());
    }

    public com.antcolonywars.core.RuleSet rules() {
        return setup.rules();
    }

    public int maxUnitsPerTeam() {
        return setup.rules().maxUnitsPerTeam();
    }

    /** Ticks one step takes for each unit type; the boss acts every ticksPerAction ticks. */
    public Map<String, Integer> moveTicks() {
        Map<String, Integer> ticks = new java.util.HashMap<>();
        setup.rules().units().forEach((type, stats) -> ticks.put(type.name(), stats.moveTicks()));
        ticks.put(com.antcolonywars.core.UnitType.BOSS.name(), setup.rules().boss().ticksPerAction());
        return ticks;
    }

    /** Price of every unit a team can train and every building it can build, under this match's rules. */
    public Map<String, com.antcolonywars.core.Cost> costs() {
        Map<String, com.antcolonywars.core.Cost> costs = new java.util.LinkedHashMap<>();
        for (com.antcolonywars.core.UnitType type : com.antcolonywars.core.UnitType.values()) {
            if (type != com.antcolonywars.core.UnitType.BOSS) {
                costs.put(type.name(), setup.rules().unitCost(type));
            }
        }
        for (com.antcolonywars.core.BuildingType type : com.antcolonywars.core.BuildingType.values()) {
            if (type != com.antcolonywars.core.BuildingType.ROCK) {
                costs.put(type.name(), setup.rules().buildingCost(type));
            }
        }
        return costs;
    }

    public int maxBatchCommands() {
        return setup.rules().commands().maxPerBatch();
    }

    public record Checkpoint(MatchState state, CommandQueue queue) {
    }

    public record Log(List<GameEvent> events, List<CommandRejection> rejections) {
    }

    public record EnqueueResult(int queuedCount, List<String> refusedSubjects, boolean matchFinished) {
        public EnqueueResult {
            refusedSubjects = List.copyOf(refusedSubjects);
        }
    }
}
