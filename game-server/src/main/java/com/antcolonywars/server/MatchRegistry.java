package com.antcolonywars.server;

import com.antcolonywars.core.QueueTickResult;
import com.antcolonywars.core.MatchSetup;
import com.antcolonywars.core.MatchState;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class MatchRegistry {
    private final Map<String, MatchCoordinator> coordinators;
    private final Map<String, TickMetrics> tickMetrics = new ConcurrentHashMap<>();
    private final GameProfileProperties.Limits limits;
    private final Clock clock;
    private final MatchPersistence persistence;

    MatchRegistry(
            MatchSetup template,
            List<String> matchIds,
            GameProfileProperties.Limits limits,
            Clock clock,
            MatchPersistence persistence
    ) {
        this.limits = limits;
        this.clock = clock;
        this.persistence = persistence;
        Map<String, MatchCoordinator> configured = new LinkedHashMap<>();
        for (String matchId : matchIds) {
            MatchSetup setup = copyForMatch(template, matchId);
            MatchCoordinator coordinator = restoreOrCreate(setup);
            configured.put(matchId, coordinator);
            tickMetrics.put(matchId, new TickMetrics(0, 0, 0));
        }
        coordinators = new ConcurrentHashMap<>(configured);
    }

    MatchRegistry(MatchCoordinator coordinator) {
        String matchId = coordinator.state().matchId();
        coordinators = new ConcurrentHashMap<>(Map.of(matchId, coordinator));
        limits = null;
        clock = null;
        persistence = null;
        tickMetrics.put(matchId, new TickMetrics(0, 0, 0));
    }

    public synchronized MatchCoordinator register(MatchSetup setup) {
        MatchCoordinator existing = coordinators.get(setup.matchId());
        if (existing != null) {
            return existing;
        }
        if (limits == null || clock == null || persistence == null) {
            throw new IllegalStateException("This registry does not support dynamic matches");
        }
        MatchCoordinator coordinator = restoreOrCreate(setup);
        coordinators.put(setup.matchId(), coordinator);
        tickMetrics.put(setup.matchId(), new TickMetrics(0, 0, 0));
        return coordinator;
    }

    /**
     * A stored snapshot from another map or rules version, or one saved in an older format that no longer reads
     * (such as before units carried {@code maxHp}), is discarded and the match starts fresh.
     */
    private MatchCoordinator restoreOrCreate(MatchSetup setup) {
        MatchState restored;
        try {
            restored = persistence.load(setup.matchId()).orElse(null);
        } catch (IllegalStateException unreadable) {
            restored = null;
        }
        try {
            return new MatchCoordinator(setup, restored, limits, clock, persistence);
        } catch (IllegalArgumentException exception) {
            if (restored == null) {
                throw exception;
            }
            return new MatchCoordinator(setup, null, limits, clock, persistence);
        }
    }

    /** A match kept in memory only, such as a tutorial; it is neither saved nor restored. */
    public synchronized MatchCoordinator registerTransient(MatchSetup setup) {
        if (coordinators.containsKey(setup.matchId())) {
            throw new IllegalStateException("Match already exists: " + setup.matchId());
        }
        MatchCoordinator coordinator = new MatchCoordinator(
                setup, null, limits == null ? new GameProfileProperties.Limits(250) : limits,
                clock == null ? Clock.systemUTC() : clock, MatchPersistence.none()
        );
        coordinators.put(setup.matchId(), coordinator);
        tickMetrics.put(setup.matchId(), new TickMetrics(0, 0, 0));
        return coordinator;
    }

    public synchronized void unregister(String matchId) {
        coordinators.remove(matchId);
        tickMetrics.remove(matchId);
    }

    public Optional<MatchCoordinator> find(String matchId) {
        return Optional.ofNullable(coordinators.get(matchId));
    }

    public MatchCoordinator require(String matchId) {
        MatchCoordinator coordinator = coordinators.get(matchId);
        if (coordinator == null) {
            throw new IllegalArgumentException("Unknown match: " + matchId);
        }
        return coordinator;
    }

    /** Advances every match by one tick. */
    public List<QueueTickResult> advanceTicks() {
        return advance(false);
    }

    /** Advances only the matches whose speed gives them this base tick of the scheduler. */
    public List<QueueTickResult> advanceDueTicks() {
        return advance(true);
    }

    private List<QueueTickResult> advance(boolean bySpeed) {
        return coordinators.entrySet().stream().filter(entry -> !bySpeed || entry.getValue().dueForTick()).map(entry -> {
            long started = System.nanoTime();
            QueueTickResult result = entry.getValue().advanceTick();
            long elapsedMicros = Math.max(0, (System.nanoTime() - started) / 1_000);
            tickMetrics.compute(entry.getKey(), (ignored, current) -> new TickMetrics(
                    elapsedMicros,
                    Math.max(current == null ? 0 : current.maxTickMicros(), elapsedMicros),
                    current == null ? 1 : current.sampleCount() + 1
            ));
            return result;
        }).toList();
    }

    public List<MatchRuntime> runtimes() {
        return coordinators.entrySet().stream()
                .filter(entry -> !entry.getKey().startsWith(TutorialService.MATCH_PREFIX)
                        && !entry.getKey().startsWith(BotMatchService.MATCH_PREFIX))
                .map(entry -> {
            MatchState state = entry.getValue().state();
            TickMetrics metrics = tickMetrics.get(entry.getKey());
            return new MatchRuntime(
                    state.matchId(), state.status().name(), state.revision(), state.simulationTick(),
                    metrics.lastTickMicros(), metrics.maxTickMicros(), metrics.sampleCount()
            );
        }).toList();
    }

    private MatchSetup copyForMatch(MatchSetup template, String matchId) {
        return new MatchSetup(
                template.setupId(), matchId, template.mapWidth(), template.mapHeight(), template.rules(),
                template.teams(), template.units(), template.headquarters(), template.resourceNodes(), template.buildings(),
                template.terrain()
        );
    }

    public record MatchRuntime(
            String matchId,
            String status,
            long revision,
            long simulationTick,
            long lastTickMicros,
            long maxTickMicros,
            long tickSamples
    ) {
    }

    private record TickMetrics(long lastTickMicros, long maxTickMicros, long sampleCount) {
    }
}
