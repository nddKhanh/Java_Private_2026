package com.antcolonywars.server;

import com.antcolonywars.core.QueueTickResult;
import com.antcolonywars.core.RuleSet;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Tutorial matches: one per browser, kept in memory only, played without an account.
 * The token handed out on start controls the player's team, like a session token does in a lobby match.
 */
@Component
public class TutorialService {
    public static final String MATCH_PREFIX = "tutorial-";
    /** Tutorials kept at once; the oldest is dropped beyond this. */
    private static final int MAX_TUTORIALS = 200;

    private final MatchRegistry matchRegistry;
    private final TutorialScenario scenario;
    private final RuleSet rules;
    private final GameProfileProperties.Vision vision;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, TutorialDirector> directors = new LinkedHashMap<>();

    public TutorialService(MatchRegistry matchRegistry, ObjectMapper objectMapper, GameProfileProperties profile) {
        this.matchRegistry = matchRegistry;
        this.scenario = TutorialScenario.load(objectMapper);
        this.rules = scenario.ruleSet(objectMapper, profile.rules(), profile.limits().tickMillis());
        this.vision = profile.rules() == null ? null : profile.rules().vision();
    }

    /** Continues the tutorial the browser already has, or starts a new one when there is none or restart is set. */
    public synchronized Started start(String matchId, String token, boolean restart) {
        TutorialDirector existing = matchId == null ? null : directors.get(matchId);
        if (existing != null && sameToken(existing.token(), token)) {
            if (!restart) {
                return new Started(matchId, token, true);
            }
            remove(matchId);
        }
        while (directors.size() >= MAX_TUTORIALS) {
            remove(directors.keySet().iterator().next());
        }
        String newMatchId = MATCH_PREFIX + randomText(6);
        String newToken = randomText(24);
        MatchCoordinator coordinator = matchRegistry.registerTransient(scenario.setup(newMatchId, rules));
        directors.put(newMatchId, new TutorialDirector(scenario, coordinator, newToken, vision));
        return new Started(newMatchId, newToken, false);
    }

    public synchronized Optional<TutorialDirector> find(String matchId) {
        return Optional.ofNullable(matchId == null ? null : directors.get(matchId));
    }

    public boolean owns(String matchId) {
        return matchId != null && matchId.startsWith(MATCH_PREFIX);
    }

    /** The player's team for the tutorial's own token; null for any other token. */
    public String resolveTeamId(String matchId, String token) {
        return find(matchId)
                .filter(director -> sameToken(director.token(), token))
                .map(director -> TutorialScenario.PLAYER_TEAM)
                .orElse(null);
    }

    /** True when the tick changed what the tutorial shows. */
    public boolean afterTick(QueueTickResult result) {
        return find(result.state().matchId()).map(director -> director.afterTick(result)).orElse(false);
    }

    private void remove(String matchId) {
        directors.remove(matchId);
        matchRegistry.unregister(matchId);
    }

    private String randomText(int bytes) {
        byte[] value = new byte[bytes];
        random.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value).toLowerCase(java.util.Locale.ROOT);
    }

    private static boolean sameToken(String expected, String actual) {
        return actual != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8)
        );
    }

    public record Started(String matchId, String token, boolean resumed) {
    }
}
