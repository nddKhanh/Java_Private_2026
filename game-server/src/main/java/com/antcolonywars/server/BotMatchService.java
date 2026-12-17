package com.antcolonywars.server;

import com.antcolonywars.core.MatchSetup;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.MatchStatus;
import com.antcolonywars.core.QueueTickResult;
import com.antcolonywars.core.RuleSet;
import com.antcolonywars.core.Team;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Matches with teams played by the computer. One per browser is played without an account and kept in memory only;
 * the others start from a lobby and can be joined with their match code.
 * They use the rules of real matches except that no team has a unit limit.
 */
@Component
public class BotMatchService {
    static final String MATCH_PREFIX = "bot-";
    static final String PLAYER_TEAM = "TEAM_1";
    static final String BOT_TEAM = "TEAM_2";
    /** A unit limit this high counts as none. */
    static final int NO_UNIT_LIMIT = 1_000_000;
    /** Most teams of a lobby with bots. */
    static final int MAX_TEAMS = 5;
    private static final int MAPS = 3;
    /** Maps for each number of teams from three on. */
    private static final int TEAM_MAPS = 2;
    /** Matches kept at once; the oldest is dropped beyond this. */
    private static final int MAX_MATCHES = 200;

    private final MatchRegistry matchRegistry;
    private final MapScriptParser mapScriptParser;
    private final GameProfileProperties.Vision vision;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, BotMatch> matches = new LinkedHashMap<>();
    /** Matches started from a lobby, by match code. */
    private final Map<String, BotMatch> lobbyMatches = new ConcurrentHashMap<>();
    /** Fallen teams of each match, with the brain that plays on for the ones a player has lost. */
    private final Map<String, Map<String, Optional<BotBrain>>> takenOver = new ConcurrentHashMap<>();

    public BotMatchService(MatchRegistry matchRegistry, MapScriptParser mapScriptParser, GameProfileProperties profile) {
        this.matchRegistry = matchRegistry;
        this.mapScriptParser = mapScriptParser;
        this.vision = profile.rules().vision();
    }

    /** Continues the match the browser already has, or starts a new one when there is none or restart is set. */
    public synchronized Started start(String matchId, String token, String difficulty, boolean restart) {
        BotMatch existing = matchId == null ? null : matches.get(matchId);
        if (existing != null && sameToken(existing.token(), token)) {
            if (!restart) {
                return new Started(matchId, token, true);
            }
            remove(matchId);
        }
        while (matches.size() >= MAX_MATCHES) {
            remove(matches.keySet().iterator().next());
        }
        String newMatchId = MATCH_PREFIX + randomText(6);
        String newToken = randomText(24);
        MatchCoordinator coordinator = matchRegistry.registerTransient(soloSetup(newMatchId, 1 + random.nextInt(MAPS)));
        matches.put(newMatchId, new BotMatch(
                coordinator, newToken, Map.of(BOT_TEAM, BotDifficulty.of(difficulty)), vision, random.nextLong()
        ));
        return new Started(newMatchId, newToken, false);
    }

    /** Bots start playing a lobby match that has just been registered. */
    void attach(MatchCoordinator coordinator, Map<String, BotDifficulty> bots) {
        lobbyMatches.put(coordinator.state().matchId(), new BotMatch(
                coordinator, null, bots, vision, random.nextLong()
        ));
    }

    /** Drops what is kept of a lobby match that has been removed. */
    void detach(String matchId) {
        lobbyMatches.remove(matchId);
        takenOver.remove(matchId);
    }

    /** Script of a map for that many teams, two to MAX_TEAMS. */
    String randomScript(int teams) {
        return teams == 2 ? script("bot/map-" + (1 + random.nextInt(MAPS)) + ".json")
                : script("bot/teams-" + teams + "-" + (1 + random.nextInt(TEAM_MAPS)) + ".json");
    }

    /** The match of a map script, without a unit limit. */
    MatchSetup lobbySetup(String matchCode, String mapScript) {
        return unlimited(matchCode, mapScriptParser.parse(matchCode, mapScript).setup());
    }

    MatchSetup soloSetup(String matchId, int map) {
        MatchSetup setup = unlimited("bot-map-" + map, mapScriptParser.parse(matchId, script("bot/map-" + map + ".json")).setup());
        List<Team> teams = setup.teams().stream().map(team -> switch (team.id()) {
            case PLAYER_TEAM -> new Team(team.id(), "Đội của bạn", "#2563eb", team.factionId());
            case BOT_TEAM -> new Team(team.id(), "Bot", "#dc2626", team.factionId());
            default -> team;
        }).toList();
        return new MatchSetup(
                setup.setupId(), matchId, setup.mapWidth(), setup.mapHeight(), setup.rules(), teams, setup.units(),
                setup.headquarters(), setup.resourceNodes(), setup.buildings(), setup.terrain()
        );
    }

    private static MatchSetup unlimited(String setupId, MatchSetup parsed) {
        RuleSet unlimited = parsed.rules().withMaxUnits(NO_UNIT_LIMIT);
        return new MatchSetup(
                setupId, parsed.matchId(), parsed.mapWidth(), parsed.mapHeight(), unlimited, parsed.teams(), parsed.units(),
                parsed.headquarters(), parsed.resourceNodes(), parsed.buildings(), parsed.terrain()
        );
    }

    private static String script(String resource) {
        try (InputStream input = BotMatchService.class.getClassLoader().getResourceAsStream(resource)) {
            if (input == null) {
                throw new IllegalStateException("Missing " + resource);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Unreadable " + resource, exception);
        }
    }

    synchronized Optional<BotMatch> find(String matchId) {
        if (matchId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(matches.getOrDefault(matchId, lobbyMatches.get(matchId)));
    }

    boolean owns(String matchId) {
        return matchId != null && matchId.startsWith(MATCH_PREFIX);
    }

    /** The player's team for the match's own token; null for any other token. */
    String resolveTeamId(String matchId, String token) {
        return find(matchId).filter(match -> match.solo() && sameToken(match.token(), token)).map(match -> PLAYER_TEAM).orElse(null);
    }

    /** Returns the teams whose headquarters has fallen since the last call; a hard bot plays on with what they have. */
    Set<String> afterTick(QueueTickResult result) {
        MatchState state = result.state();
        String matchId = state.matchId();
        if (matchId.startsWith(TutorialService.MATCH_PREFIX)) {
            return Set.of();
        }
        BotMatch match = find(matchId).orElse(null);
        if (match != null) {
            match.afterTick(result);
        }
        Set<String> fallen = fallenTeams(state);
        if (fallen.isEmpty()) {
            return Set.of();
        }
        Map<String, Optional<BotBrain>> known = takenOver.computeIfAbsent(matchId, key -> new HashMap<>());
        Set<String> news = new HashSet<>();
        MatchCoordinator coordinator = matchRegistry.find(matchId).orElse(null);
        for (String team : fallen) {
            if (coordinator == null || known.containsKey(team)) {
                continue;
            }
            news.add(team);
            boolean playedByBot = match != null && match.plays(team);
            known.put(team, playedByBot || state.status() == MatchStatus.FINISHED ? Optional.empty()
                    : Optional.of(new BotBrain(coordinator, team, vision, random.nextLong())));
            if (!playedByBot) {
                coordinator.clearQueues(team);
            }
        }
        if (state.status() == MatchStatus.RUNNING && (match == null || !match.view().paused())) {
            known.values().forEach(brain -> brain.ifPresent(BotBrain::afterTick));
        }
        return news;
    }

    /** Teams that had a headquarters and have none standing. */
    static Set<String> fallenTeams(MatchState state) {
        Set<String> fallen = new HashSet<>();
        Set<String> standing = new HashSet<>();
        state.headquarters().forEach(hq -> (hq.hp() > 0 ? standing : fallen).add(hq.teamId()));
        fallen.removeAll(standing);
        return fallen;
    }

    private void remove(String matchId) {
        matches.remove(matchId);
        takenOver.remove(matchId);
        matchRegistry.unregister(matchId);
    }

    private String randomText(int bytes) {
        byte[] value = new byte[bytes];
        random.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value).toLowerCase(Locale.ROOT);
    }

    private static boolean sameToken(String expected, String actual) {
        return actual != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8)
        );
    }

    public record Started(String matchId, String token, boolean resumed) {
    }
}
