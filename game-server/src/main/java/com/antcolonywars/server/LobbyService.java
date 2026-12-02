package com.antcolonywars.server;

import com.antcolonywars.core.MatchSetup;
import com.antcolonywars.core.Team;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Service
public class LobbyService {
    private static final char[] CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private final JdbcTemplate jdbcTemplate;
    private final AccountService accountService;
    private final MapScriptParser mapScriptParser;
    private final MatchRegistry matchRegistry;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final OnlineProperties online;
    private final SecureRandom secureRandom = new SecureRandom();

    public LobbyService(
            JdbcTemplate jdbcTemplate,
            AccountService accountService,
            MapScriptParser mapScriptParser,
            MatchRegistry matchRegistry,
            ObjectMapper objectMapper,
            Clock clock,
            OnlineProperties online
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.accountService = accountService;
        this.mapScriptParser = mapScriptParser;
        this.matchRegistry = matchRegistry;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.online = online;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void restoreStartedMatches() {
        jdbcTemplate.query(
                "SELECT match_code, setup_json FROM game_lobby WHERE status = 'RUNNING'",
                (resultSet, rowNumber) -> new String[]{resultSet.getString("match_code"), resultSet.getString("setup_json")}
        ).forEach(row -> {
            try {
                matchRegistry.register(currentSetup(row[0], row[1]));
            } catch (RuntimeException ignored) {
                // A match whose map script no longer fits the current rules stays unavailable.
            }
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
            matchRegistry.register(currentSetup(code, lobby.setupJson()));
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
                "SELECT team_id, display_name, color FROM game_lobby_team WHERE match_code = ?",
                (resultSet, rowNumber) -> {
                    String teamId = resultSet.getString("team_id");
                    return new TeamView(
                            teamId, resultSet.getString("display_name"), resultSet.getString("color"),
                            lobby.accountsPerTeam(), members(matchCode, teamId)
                    );
                },
                matchCode
        ));
        teams.sort(java.util.Comparator.comparing(TeamView::teamId, LobbyService::compareTeamIds));
        return new LobbyView(
                lobby.matchCode(), lobby.status(), account.id(),
                lobby.ownerAccountId().equals(account.id()), teams, members(matchCode, null)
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
                "SELECT match_code, owner_account_id, setup_json, status, accounts_per_team FROM game_lobby "
                        + "WHERE match_code = ? FOR UPDATE",
                (resultSet, rowNumber) -> lobbyRow(resultSet), matchCode
        ).stream().findFirst().orElseThrow(() -> notFound());
    }

    private LobbyRow requireLobby(String matchCode) {
        return jdbcTemplate.query(
                "SELECT match_code, owner_account_id, setup_json, status, accounts_per_team "
                        + "FROM game_lobby WHERE match_code = ?",
                (resultSet, rowNumber) -> lobbyRow(resultSet), matchCode
        ).stream().findFirst().orElseThrow(() -> notFound());
    }

    private LobbyRow lobbyRow(java.sql.ResultSet resultSet) throws java.sql.SQLException {
        return new LobbyRow(
                resultSet.getString("match_code"),
                resultSet.getString("owner_account_id"),
                resultSet.getString("setup_json"), resultSet.getString("status"),
                resultSet.getInt("accounts_per_team")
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
                setup = mapScriptParser.parse(matchCode, mapScript).setup();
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
            String status, int accountsPerTeam
    ) {
    }

    /** approved: may watch the match from the spectator seats. */
    public record MemberView(String accountId, String username, boolean approved) {
    }

    public record TeamView(
            String teamId, String displayName, String color, int capacity, List<MemberView> members
    ) {
    }

    public record LobbyView(
            String matchCode, String status, String currentAccountId,
            boolean owner, List<TeamView> teams, List<MemberView> spectators
    ) {
    }

}
