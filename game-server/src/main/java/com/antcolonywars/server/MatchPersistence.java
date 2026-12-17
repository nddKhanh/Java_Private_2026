package com.antcolonywars.server;

import com.antcolonywars.core.MatchState;

import java.util.Optional;

/** Keeps the latest state of each match, so a restarted server resumes it. */
public interface MatchPersistence {
    Optional<MatchState> load(String matchId);

    void save(MatchState state);

    static MatchPersistence none() {
        return NoOpMatchPersistence.INSTANCE;
    }

    enum NoOpMatchPersistence implements MatchPersistence {
        INSTANCE;

        @Override
        public Optional<MatchState> load(String matchId) {
            return Optional.empty();
        }

        @Override
        public void save(MatchState state) {
        }
    }
}
