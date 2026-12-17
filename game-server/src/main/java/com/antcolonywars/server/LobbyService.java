package com.antcolonywars.server;

import com.antcolonywars.core.MatchSetup;
import com.antcolonywars.core.MatchStatus;
import com.antcolonywars.core.Team;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
public class LobbyService {
    /** Players who may share one team of a lobby with bots. */
    private static final int BOT_LOBBY_SEATS = 5;
    /** Fewest units a team may own, and the units every seated player adds to the whole match. */
    private static final int MIN_UNITS_PER_TEAM = 30;
    private static final int UNITS_PER_PLAYER = 10;
    /** How long a finished match stays open for its players to look at. */
    private static final long FINISHED_KEPT_MS = 60 * 60_000L;
    /** How long a lobby or match in which nothing happens is kept. */
    private static final long IDLE_KEPT_MS = 24 * 60 * 60_000L;
    private static final char[] CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private final JdbcTemplate jdbcTemplate;
    private final AccountService accountService;
    private final MapScriptParser mapScriptParser;
    private final MatchRegistry matchRegistry;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final OnlineProperties online;
    private final BotMatchService botMatchService;
    private final SecureRandom secureRandom = new SecureRandom();

    public LobbyService(
            JdbcTemplate jdbcTemplate,
            AccountService accountService,
            MapScriptParser mapScriptParser,
            MatchRegistry matchRegistry,
            ObjectMapper objectMapper,
            Clock clock,
            OnlineProperties online,
            BotMatchService botMatchService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.accountService = accountService;
        this.mapScriptParser = mapScriptParser;
        this.matchRegistry = matchRegistry;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.online = online;
        this.botMatchService = botMatchService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void restoreStartedMatches() {
        jdbcTemplate.query(
                "SELECT match_code, setup_json FROM game_lobby WHERE status = 'RUNNING'",
                (resultSet, rowNumber) -> new String[]{resultSet.getString("match_code"), resultSet.getString("setup_json")}
        ).forEach(row -> {
            try {
                attachBots(row[0], matchRegistry.register(currentSetup(row[0], row[1])));
            } catch (RuntimeException ignored) {
                // A match whose map script no longer fits the current rules stays unavailable.
            }
        });
        removeOldMatches();
    }

    /** Removes the matches that ended or that nobody has touched for long. */
    @Scheduled(initialDelay = 60, fixedDelay = 60, timeUnit = TimeUnit.MINUTES)
    public void removeOldMatches() {
        long now = clock.millis();
        jdbcTemplate.query(
                "SELECT l.match_code, GREATEST(l.created_at_ms, COALESCE(l.started_at_ms, 0), COALESCE(s.updated_at_ms, 0)) AS used_at "
                        + "FROM game_lobby l LEFT JOIN match_snapshot s ON s.match_id = l.match_code",
                (resultSet, rowNumber) -> Map.entry(resultSet.getString("match_code"), resultSet.getLong("used_at"))
        ).forEach(match -> {
            String code = match.getKey();
            boolean finished = matchRegistry.find(code)
                    .map(coordinator -> coordinator.state().status() == MatchStatus.FINISHED).orElse(false);
            if (now - match.getValue() < (finished ? FINISHED_KEPT_MS : IDLE_KEPT_MS)) {
                return;
            }
            jdbcTemplate.update("DELETE FROM game_lobby WHERE match_code = ?", code);
            jdbcTemplate.update("DELETE FROM match_snapshot WHERE match_id = ?", code);
            matchRegistry.unregister(code);
            botMatchService.detach(code);
        });
    }

    @Transactional
    public LobbyView create(String sessionToken, String mapScript) {
        AccountService.Account account = accountService.requireAccount(sessionToken);
        String matchCode = createUniqueCode();
        MapScriptParser.ParsedMap parsed = mapScriptParser.parse(matchCode, mapScript);
        MatchSetup setup = parsed.setup();
        jdbcTemplate.update(
                "INSERT INTO game_lobby(match_code, owner_account_id, setup_json, map_script, status, accounts_per_team, created_at_ms) "
                        + "VALUES (?, ?, ?, ?, 'WAITING', ?, ?)",
                matchCode, account.id(), writeSetup(setup), mapScript,
                parsed.accountsPerTeam(), clock.millis()
        );
        for (Team team : setup.teams()) {
            if (Team.NEUTRAL_ID.equals(team.id())) {
                continue;
            }
            jdbcTemplate.update(
                    "INSERT INTO game_lobby_team(match_code, team_id, display_name, color) VALUES (?, ?, ?, ?)",
                    matchCode, team.id(), team.displayName(), team.color()
            );
        }
        jdbcTemplate.update(
                "INSERT INTO game_lobby_member(match_code, team_id, account_id, joined_at_ms) VALUES (?, ?, ?, ?)",
                matchCode, setup.teams().getFirst().id(), account.id(), clock.millis()
        );
        return viewFor(account, matchCode);
    }

    /** A lobby of MAX_TEAMS teams for a match with bots; teams left empty do not play. */
    @Transactional
    public LobbyView createWithBots(String sessionToken) {
        AccountService.Account account = accountService.requireAccount(sessionToken);
        String matchCode = createUniqueCode();
        String mapScript = botMatchService.randomScript(BotMatchService.MAX_TEAMS);
        MatchSetup setup = botMatchService.lobbySetup(matchCode, mapScript);
        jdbcTemplate.update(
                "INSERT INTO game_lobby(match_code, owner_account_id, setup_json, map_script, status, accounts_per_team, "
                        + "created_at_ms, bot_lobby) VALUES (?, ?, ?, ?, 'WAITING', ?, ?, TRUE)",
                matchCode, account.id(), writeSetup(setup), mapScript, BOT_LOBBY_SEATS, clock.millis()
        );
        for (Team team : setup.teams()) {
            if (!Team.NEUTRAL_ID.equals(team.id())) {
                jdbcTemplate.update(
                        "INSERT INTO game_lobby_team(match_code, team_id, display_name, color) VALUES (?, ?, ?, ?)",
                        matchCode, team.id(), team.displayName(), team.color()
                );
            }
        }
        jdbcTemplate.update(
                "INSERT INTO game_lobby_member(match_code, team_id, account_id, joined_at_ms) VALUES (?, ?, ?, ?)",
                matchCode, setup.teams().getFirst().id(), account.id(), clock.millis()
        );
        return viewFor(account, matchCode);
    }

    /** Owner only, before the start: puts a bot of that level in a team nobody sits in, or takes it out. */
    @Transactional
    public LobbyView setBot(String sessionToken, String matchCode, String teamId, String level) {
        AccountService.Account account = accountService.requireAccount(sessionToken);
        String code = normalizeCode(matchCode);
        LobbyRow lobby = lockLobby(code);
        if (!lobby.ownerAccountId().equals(account.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_MATCH_OWNER", "Only the match owner can add bots");
        }
        if (!lobby.botLobby()) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_BOT_LOBBY", "This lobby has no bots");
        }
        if (!"WAITING".equals(lobby.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "MATCH_ALREADY_STARTED", "Bots are fixed once the match starts");
        }
        if (level != null && java.util.Arrays.stream(BotDifficulty.values()).noneMatch(item -> item.name().equals(level))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_BOT_LEVEL", "Bot level must be EASY, NORMAL or HARD");
        }
        if (level != null && teamId != null && !members(code, teamId).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "TEAM_HAS_PLAYERS", "A player already sits in this team");
        }
        int updated = jdbcTemplate.update(
                "UPDATE game_lobby_team SET bot_level = ? WHERE match_code = ? AND team_id = ?", level, code, teamId
        );
        if (updated == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "TEAM_NOT_FOUND", "This team is not in the match");
        }
        return viewFor(account, code);
    }

    /** Owner only, in a match with bots that has started. */
    public void setPaused(String sessionToken, String matchCode, boolean paused) {
        AccountService.Account account = accountService.requireAccount(sessionToken);
        String code = normalizeCode(matchCode);
        if (!requireLobby(code).ownerAccountId().equals(account.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_MATCH_OWNER", "Only the match owner can pause it");
        }
        botMatchService.find(code).orElseThrow(() -> new ApiException(
                HttpStatus.CONFLICT, "MATCH_NOT_STARTED", "Start the match with bots before pausing it"
        )).setPaused(paused);
    }

    /**
     * Keeps the teams that have a player or a bot, numbered from 1, and picks a map for that many.
     * Returns the setup the match starts with.
     */
    private MatchSetup settleBotTeams(String code) {
        List<String> playing = jdbcTemplate.query(
                "SELECT team_id FROM game_lobby_team t WHERE match_code = ? AND (bot_level IS NOT NULL OR EXISTS ("
                        + "SELECT 1 FROM game_lobby_member m WHERE m.match_code = t.match_code AND m.team_id = t.team_id))",
                (resultSet, rowNumber) -> resultSet.getString("team_id"), code
        ).stream().sorted(LobbyService::compareTeamIds).toList();
        if (playing.size() < 2) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_ENOUGH_TEAMS", "At least two teams need a player or a bot");
        }
        for (int index = 0; index < playing.size(); index++) {
            String from = playing.get(index);
            String to = "TEAM_" + (index + 1);
            if (!from.equals(to)) {
                jdbcTemplate.update("UPDATE game_lobby_team SET bot_level = (SELECT bot_level FROM game_lobby_team "
                        + "WHERE match_code = ? AND team_id = ?) WHERE match_code = ? AND team_id = ?", code, from, code, to);
                jdbcTemplate.update("UPDATE game_lobby_member SET team_id = ? WHERE match_code = ? AND team_id = ?", to, code, from);
                jdbcTemplate.update("UPDATE game_lobby_team SET bot_level = NULL WHERE match_code = ? AND team_id = ?", code, from);
            }
        }
        for (int number = playing.size() + 1; number <= BotMatchService.MAX_TEAMS; number++) {
            jdbcTemplate.update("DELETE FROM game_lobby_team WHERE match_code = ? AND team_id = ?", code, "TEAM_" + number);
        }
        String mapScript = botMatchService.randomScript(playing.size());
        MatchSetup setup = botMatchService.lobbySetup(code, mapScript);
        jdbcTemplate.update("UPDATE game_lobby SET map_script = ?, setup_json = ? WHERE match_code = ?",
                mapScript, writeSetup(setup), code);
        return setup;
    }

    /** Every seated player adds units, shared evenly by the teams, so a crowded match allows larger armies. */
    private MatchSetup limitUnits(String code, MatchSetup setup) {
        Integer players = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM game_lobby_member WHERE match_code = ? AND team_id IS NOT NULL", Integer.class, code
        );
        long teams = setup.teams().stream().filter(team -> !Team.NEUTRAL_ID.equals(team.id())).count();
        int limit = (int) Math.max(MIN_UNITS_PER_TEAM, (players == null ? 0 : players) * UNITS_PER_PLAYER / teams);
        MatchSetup limited = new MatchSetup(
                setup.setupId(), setup.matchId(), setup.mapWidth(), setup.mapHeight(), setup.rules().withMaxUnits(limit),
                setup.teams(), setup.units(), setup.headquarters(), setup.resourceNodes(), setup.buildings(), setup.terrain()
        );
        jdbcTemplate.update("UPDATE game_lobby SET setup_json = ? WHERE match_code = ?", writeSetup(limited), code);
        return limited;
    }

    /** The players of a team that has lost move to the spectator seats and may watch on. */
    public void seatFallenTeam(String matchId, String teamId) {
        if (isLobbyMatch(matchId)) {
            jdbcTemplate.update(
                    "UPDATE game_lobby_member SET lost_team_id = team_id, team_id = NULL, "
                            + "spectator_approved = TRUE WHERE match_code = ? AND team_id = ?",
                    matchId, teamId
            );
        }
    }

    /** The team a spectator lost in this match; null for anyone else. */
    public String lostTeam(String matchId, String token) {
        return accountService.findAccount(token).flatMap(account -> jdbcTemplate.query(
                "SELECT lost_team_id FROM game_lobby_member WHERE match_code = ? AND account_id = ? AND lost_team_id IS NOT NULL",
                (resultSet, rowNumber) -> resultSet.getString("lost_team_id"), matchId, account.id()
        ).stream().findFirst()).orElse(null);
    }

    private void attachBots(String code, MatchCoordinator coordinator) {
        if (!requireLobby(code).botLobby()) {
            return;
        }
        Map<String, BotDifficulty> bots = new java.util.HashMap<>();
        jdbcTemplate.query(
                "SELECT team_id, bot_level FROM game_lobby_team WHERE match_code = ? AND bot_level IS NOT NULL",
                resultSet -> {
                    bots.put(resultSet.getString("team_id"), BotDifficulty.of(resultSet.getString("bot_level")));
                }, code
        );
        botMatchService.attach(coordinator, bots);
    }

    public LobbyView view(String sessionToken, String matchCode) {
        return viewFor(accountService.requireAccount(sessionToken), normalizeCode(matchCode));
    }

    /** The match code is the invitation: a new member enters as a spectator and then picks a free slot. */
    @Transactional
    public LobbyView join(String sessionToken, String matchCode) {
        AccountService.Account account = accountService.requireAccount(sessionToken);
        String code = normalizeCode(matchCode);
        lockLobby(code);
        if (currentTeam(code, account.id()).isEmpty()) {
            jdbcTemplate.update(
                    "INSERT INTO game_lobby_member(match_code, team_id, account_id, joined_at_ms) VALUES (?, NULL, ?, ?)",
                    code, account.id(), clock.millis()
            );
        }
        return viewFor(account, code);
    }

    /**
     * Moves the caller to a team slot, or to the spectator seats when teamId is null.
     * Seats are fixed once the match runs, so nobody can see the other side's queues by switching.
     */
    @Transactional
    public LobbyView seat(String sessionToken, String matchCode, String teamId) {
        AccountService.Account account = accountService.requireAccount(sessionToken);
        String code = normalizeCode(matchCode);
        LobbyRow lobby = lockLobby(code);
        Optional<Optional<String>> current = currentTeam(code, account.id());
        if (current.isEmpty()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_IN_MATCH", "Join the match before choosing a seat");
        }
        String target = teamId == null || teamId.isBlank() ? null : teamId.trim();
        if (Objects.equals(current.get().orElse(null), target)) {
            return viewFor(account, code);
        }
        if (!"WAITING".equals(lobby.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "MATCH_ALREADY_STARTED", "Seats are fixed once the match starts");
        }
        if (target != null) {
            Integer teamCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM game_lobby_team WHERE match_code = ? AND team_id = ?",
                    Integer.class, code, target
            );
            if (teamCount == null || teamCount == 0) {
                throw new ApiException(HttpStatus.NOT_FOUND, "TEAM_NOT_FOUND", "This team is not in the match");
            }
            Integer botCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM game_lobby_team WHERE match_code = ? AND team_id = ? AND bot_level IS NOT NULL",
                    Integer.class, code, target
            );
            if (botCount != null && botCount > 0) {
                throw new ApiException(HttpStatus.CONFLICT, "TEAM_HAS_BOT", "A bot plays this team");
            }
            Integer memberCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM game_lobby_member WHERE match_code = ? AND team_id = ?",
                    Integer.class, code, target
            );
            if (memberCount != null && memberCount >= lobby.accountsPerTeam()) {
                throw new ApiException(HttpStatus.CONFLICT, "TEAM_FULL", "This team is already full");
            }
        }
        jdbcTemplate.update(
                "UPDATE game_lobby_member SET team_id = ?, joined_at_ms = ? WHERE match_code = ? AND account_id = ?",
                target, clock.millis(), code, account.id()
        );
        return viewFor(account, code);
    }

    @Transactional
    public LobbyView start(String sessionToken, String matchCode) {
        AccountService.Account account = accountService.requireAccount(sessionToken);
        String code = normalizeCode(matchCode);
        LobbyRow lobby = lockLobby(code);
        if (!lobby.ownerAccountId().equals(account.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_MATCH_OWNER", "Only the match owner can start it");
        }
        if ("WAITING".equals(lobby.status())) {
            MatchSetup setup = lobby.botLobby() ? settleBotTeams(code)
                    : limitUnits(code, currentSetup(code, lobby.setupJson()));
            attachBots(code, matchRegistry.register(setup));
            jdbcTemplate.update(
                    "UPDATE game_lobby SET status = 'RUNNING', started_at_ms = ? WHERE match_code = ?",
                    clock.millis(), code
            );
        }
        return viewFor(account, code);
    }

    /** Only the owner changes the speed of a started match. */
    public int setSpeed(String sessionToken, String matchCode, int speed) {
        AccountService.Account account = accountService.requireAccount(sessionToken);
        String code = normalizeCode(matchCode);
        LobbyRow lobby = requireLobby(code);
        if (!lobby.ownerAccountId().equals(account.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_MATCH_OWNER", "Only the match owner can change its speed");
        }
        MatchCoordinator coordinator = matchRegistry.find(code).orElseThrow(() -> new ApiException(
                HttpStatus.CONFLICT, "MATCH_NOT_STARTED", "Start the match before changing its speed"
        ));
        if (speed < 1 || speed > MatchCoordinator.MAX_SPEED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SPEED",
                    "Speed must be between 1 and " + MatchCoordinator.MAX_SPEED);
        }
        coordinator.setSpeed(speed);
        return speed;
    }

    public String resolveTeamId(String matchId, String token) {
        if (matchId == null || token == null || token.isBlank()) {
            return null;
        }
        String code = matchId.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z2-9]{6}")) {
            return null;
        }
        // Control needs the session of a seated member.
        return accountService.findAccount(token)
                .flatMap(account -> currentTeam(code, account.id()))
                .flatMap(team -> team)
                .orElse(null);
    }

    /** True when the session belongs to a member of this lobby match, seated or not. */
    public boolean isMember(String matchId, String token) {
        String code = matchId == null ? "" : matchId.trim().toUpperCase(Locale.ROOT);
        return code.matches("[A-Z2-9]{6}") && accountService.findAccount(token)
                .flatMap(account -> currentTeam(code, account.id()))
                .isPresent();
    }

    /** True for a member who may watch; online only the owner and approved members of the spectator seats. */
    public boolean canSpectate(String matchId, String token) {
        if (!online.enabled()) {
            return isMember(matchId, token);
        }
        String code = matchId == null ? "" : matchId.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z2-9]{6}")) {
            return false;
        }
        return accountService.findAccount(token).map(account -> {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM game_lobby_member lm JOIN game_lobby l ON l.match_code = lm.match_code "
                            + "WHERE lm.match_code = ? AND lm.account_id = ? AND lm.team_id IS NULL "
                            + "AND (lm.spectator_approved = TRUE OR l.owner_account_id = lm.account_id)",
                    Integer.class, code, account.id()
            );
            return count != null && count > 0;
        }).orElse(false);
    }

    /** Owner only; lets one member of the spectator seats watch the match. */
    @Transactional
    public LobbyView approveSpectator(String sessionToken, String matchCode, String accountId) {
        AccountService.Account account = accountService.requireAccount(sessionToken);
        String code = normalizeCode(matchCode);
        LobbyRow lobby = lockLobby(code);
        if (!lobby.ownerAccountId().equals(account.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_MATCH_OWNER", "Only the match owner can approve spectators");
        }
        int updated = jdbcTemplate.update(
                "UPDATE game_lobby_member SET spectator_approved = TRUE "
                        + "WHERE match_code = ? AND account_id = ? AND team_id IS NULL",
                code, accountId
        );
        if (updated == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "SPECTATOR_NOT_FOUND", "This account is not in the spectator seats");
        }
        return viewFor(account, code);
    }

    /** True when the match was created from a lobby rather than the server profile. */
    public boolean isLobbyMatch(String matchId) {
        String code = matchId == null ? "" : matchId.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z2-9]{6}")) {
            return false;
        }
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM game_lobby WHERE match_code = ?", Integer.class, code
        );
        return count != null && count > 0;
    }

    private LobbyView viewFor(AccountService.Account account, String matchCode) {
        LobbyRow lobby = requireLobby(matchCode);
        if (currentTeam(matchCode, account.id()).isEmpty()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_IN_MATCH", "Join the match before opening its lobby");
        }
        List<TeamView> teams = new java.util.ArrayList<>(jdbcTemplate.query(
                "SELECT team_id, display_name, color, bot_level FROM game_lobby_team WHERE match_code = ?",
                (resultSet, rowNumber) -> {
                    String teamId = resultSet.getString("team_id");
                    return new TeamView(
                            teamId, resultSet.getString("display_name"), resultSet.getString("color"),
                            lobby.accountsPerTeam(), members(matchCode, teamId), resultSet.getString("bot_level")
                    );
                },
                matchCode
        ));
        teams.sort(java.util.Comparator.comparing(TeamView::teamId, LobbyService::compareTeamIds));
        return new LobbyView(
                lobby.matchCode(), lobby.status(), account.id(),
                lobby.ownerAccountId().equals(account.id()), teams, members(matchCode, null), lobby.botLobby()
        );
    }

    /** Members of one team, or the spectators when teamId is null, in joining order. */
    private List<MemberView> members(String matchCode, String teamId) {
        String filter = teamId == null ? "lm.team_id IS NULL" : "lm.team_id = ?";
        Object[] arguments = teamId == null ? new Object[]{matchCode} : new Object[]{matchCode, teamId};
        return jdbcTemplate.query(
                "SELECT a.id, a.username, (lm.spectator_approved OR l.owner_account_id = a.id) AS approved "
                        + "FROM game_lobby_member lm JOIN player_account a ON a.id = lm.account_id "
                        + "JOIN game_lobby l ON l.match_code = lm.match_code "
                        + "WHERE lm.match_code = ? AND " + filter + " ORDER BY lm.joined_at_ms",
                (resultSet, rowNumber) -> new MemberView(
                        resultSet.getString("id"), resultSet.getString("username"), !online.enabled() || resultSet.getBoolean("approved")
                ),
                arguments
        );
    }

    /** Empty when the account is not in the lobby; an empty inner value means a spectator seat. */
    private Optional<Optional<String>> currentTeam(String matchCode, String accountId) {
        return jdbcTemplate.query(
                "SELECT team_id FROM game_lobby_member WHERE match_code = ? AND account_id = ?",
                (resultSet, rowNumber) -> Optional.ofNullable(resultSet.getString("team_id")), matchCode, accountId
        ).stream().findFirst();
    }

    private LobbyRow lockLobby(String matchCode) {
        return jdbcTemplate.query(
                "SELECT match_code, owner_account_id, setup_json, status, accounts_per_team, bot_lobby FROM game_lobby "
                        + "WHERE match_code = ? FOR UPDATE",
                (resultSet, rowNumber) -> lobbyRow(resultSet), matchCode
        ).stream().findFirst().orElseThrow(() -> notFound());
    }

    private LobbyRow requireLobby(String matchCode) {
        return jdbcTemplate.query(
                "SELECT match_code, owner_account_id, setup_json, status, accounts_per_team, bot_lobby "
                        + "FROM game_lobby WHERE match_code = ?",
                (resultSet, rowNumber) -> lobbyRow(resultSet), matchCode
        ).stream().findFirst().orElseThrow(() -> notFound());
    }

    private LobbyRow lobbyRow(java.sql.ResultSet resultSet) throws java.sql.SQLException {
        return new LobbyRow(
                resultSet.getString("match_code"),
                resultSet.getString("owner_account_id"),
                resultSet.getString("setup_json"), resultSet.getString("status"),
                resultSet.getInt("accounts_per_team"), resultSet.getBoolean("bot_lobby")
        );
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "MATCH_NOT_FOUND", "Match code was not found");
    }

    private String normalizeCode(String matchCode) {
        String code = matchCode == null ? "" : matchCode.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z2-9]{6}")) {
            throw notFound();
        }
        return code;
    }

    private String createUniqueCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String code = createCode(6);
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM game_lobby WHERE match_code = ?", Integer.class, code
            );
            if (count != null && count == 0) {
                return code;
            }
        }
        throw new IllegalStateException("Could not allocate a unique match code");
    }

    private String createCode(int length) {
        char[] alphabet = CODE_ALPHABET;
        StringBuilder result = new StringBuilder(length);
        for (int index = 0; index < length; index++) {
            result.append(alphabet[secureRandom.nextInt(alphabet.length)]);
        }
        return result.toString();
    }

    private String writeSetup(MatchSetup setup) {
        try {
            return objectMapper.writeValueAsString(setup);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Cannot serialize map setup", exception);
        }
    }

    /** Stored setups from older rules are rebuilt from the original map script. */
    private MatchSetup currentSetup(String matchCode, String setupJson) {
        try {
            return readSetup(setupJson);
        } catch (IllegalStateException outdated) {
            String mapScript = jdbcTemplate.queryForObject(
                    "SELECT map_script FROM game_lobby WHERE match_code = ?", String.class, matchCode
            );
            MatchSetup setup;
            try {
                setup = requireLobby(matchCode).botLobby() ? botMatchService.lobbySetup(matchCode, mapScript)
                        : mapScriptParser.parse(matchCode, mapScript).setup();
            } catch (ApiException invalid) {
                throw new ApiException(HttpStatus.CONFLICT, "MATCH_SETUP_OUTDATED",
                        "This match was created with older rules and must be recreated");
            }
            jdbcTemplate.update(
                    "UPDATE game_lobby SET setup_json = ? WHERE match_code = ?", writeSetup(setup), matchCode
            );
            return setup;
        }
    }

    private MatchSetup readSetup(String json) {
        try {
            return objectMapper.readValue(json, MatchSetup.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Cannot deserialize map setup", exception);
        }
    }

    /** Orders TEAM_2 before TEAM_10: the number at the end of an id counts as a number. */
    static int compareTeamIds(String first, String second) {
        java.util.regex.Matcher a = TRAILING_NUMBER.matcher(first);
        java.util.regex.Matcher b = TRAILING_NUMBER.matcher(second);
        if (a.matches() && b.matches() && a.group(1).equals(b.group(1))) {
            return Long.compare(Long.parseLong(a.group(2)), Long.parseLong(b.group(2)));
        }
        return first.compareTo(second);
    }

    private static final java.util.regex.Pattern TRAILING_NUMBER = java.util.regex.Pattern.compile("(.*?)(\\d{1,18})");

    private record LobbyRow(
            String matchCode, String ownerAccountId, String setupJson,
            String status, int accountsPerTeam, boolean botLobby
    ) {
    }

    /** approved: may watch the match from the spectator seats. */
    public record MemberView(String accountId, String username, boolean approved) {
    }

    public record TeamView(
            String teamId, String displayName, String color, int capacity, List<MemberView> members,
            String botLevel
    ) {
    }

    public record LobbyView(
            String matchCode, String status, String currentAccountId,
            boolean owner, List<TeamView> teams, List<MemberView> spectators, boolean botLobby
    ) {
    }

}
