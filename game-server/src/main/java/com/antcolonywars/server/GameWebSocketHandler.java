package com.antcolonywars.server;

import com.antcolonywars.core.ActionCommand;
import com.antcolonywars.core.AttackCommand;
import com.antcolonywars.core.BuildCommand;
import com.antcolonywars.core.BuildingType;
import com.antcolonywars.core.CommandQueue;
import com.antcolonywars.core.CommandRejection;
import com.antcolonywars.core.Direction;
import com.antcolonywars.core.GameEvent;
import com.antcolonywars.core.HarvestCommand;
import com.antcolonywars.core.Headquarters;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.MoveCommand;
import com.antcolonywars.core.QueueTickResult;
import com.antcolonywars.core.SpawnCommand;
import com.antcolonywars.core.Unit;
import com.antcolonywars.core.WaitCommand;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket protocol: COMMAND and BATCH append to bot queues and are acknowledged at once;
 * queued commands run one per bot per tick and reach every viewer through STATE_UPDATED.
 */
@Component
public class GameWebSocketHandler extends TextWebSocketHandler {
    public static final int SCHEMA_VERSION = 10;

    private final MatchRegistry matchRegistry;
    private final ObjectMapper objectMapper;
    /** Torchlight radii; null shows every connection the whole map. */
    private final GameProfileProperties.Vision vision;
    /** Null where no tutorial runs, such as in unit tests. */
    private final TutorialService tutorialService;
    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();
    /** Session attribute holding the terrain rows last sent on that connection. */
    private static final String SENT_TERRAIN_ATTRIBUTE = "sentTerrain";
    /** Torchlight of each faction for the state last sent, so one update computes it once per faction. */
    private MatchState visionState;
    private final Map<Set<String>, VisionFilter.View> visionViews = new java.util.HashMap<>();

    @Autowired
    public GameWebSocketHandler(
            MatchRegistry matchRegistry, ObjectMapper objectMapper, GameProfileProperties profile,
            TutorialService tutorialService
    ) {
        this(matchRegistry, objectMapper, profile.rules() == null ? null : profile.rules().vision(), tutorialService);
    }

    GameWebSocketHandler(MatchRegistry matchRegistry, ObjectMapper objectMapper, GameProfileProperties.Vision vision) {
        this(matchRegistry, objectMapper, vision, null);
    }

    GameWebSocketHandler(
            MatchRegistry matchRegistry, ObjectMapper objectMapper, GameProfileProperties.Vision vision,
            TutorialService tutorialService
    ) {
        this.matchRegistry = matchRegistry;
        this.objectMapper = objectMapper;
        this.vision = vision;
        this.tutorialService = tutorialService;
    }

    GameWebSocketHandler(MatchCoordinator coordinator, ObjectMapper objectMapper) {
        this(new MatchRegistry(coordinator), objectMapper, (GameProfileProperties.Vision) null);
    }

    @Override
    public synchronized void afterConnectionEstablished(WebSocketSession session) throws Exception {
        sessions.add(session);
        sendState(session, coordinator(session).state(), List.of(), List.of(), true, List.of());
    }

    @Override
    protected synchronized void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        ClientMessage request;
        try {
            request = objectMapper.readValue(message.getPayload(), ClientMessage.class);
        } catch (JsonProcessingException exception) {
            sendFailure(session, null, "INVALID_JSON");
            return;
        }

        if (request.schemaVersion() != SCHEMA_VERSION) {
            sendFailure(session, request.commandId(), "UNSUPPORTED_SCHEMA_VERSION");
            return;
        }
        MatchCoordinator coordinator = coordinator(session);
        MatchState state = coordinator.state();
        if (!state.matchId().equals(request.matchId())) {
            sendFailure(session, request.commandId(), "MATCH_NOT_FOUND");
            return;
        }
        if ("GET_STATE".equals(request.type())) {
            send(session, CommandResultMessage.success(
                    state.matchId(), request.commandId(), state.revision(), state.eventSequence()
            ));
            sendState(session, state, List.of(), List.of());
            return;
        }
        String teamId = teamId(session);
        if (teamId == null) {
            sendFailure(session, request.commandId(), "UNAUTHORIZED");
            return;
        }
        switch (request.type() == null ? "" : request.type()) {
            case "COMMAND" -> handleEnqueue(session, teamId, request.commandId(), List.of(new BatchCommandMessage(
                    request.commandId(), request.action(), request.unitId(), request.displayName(),
                    request.unitType(), request.direction(), request.targetId(), request.buildingId(),
                    request.buildingType(), request.sourceId(), request.targetX(), request.targetY()
            )), coordinator);
            case "BATCH" -> handleEnqueue(session, teamId, request.commandId(), request.commands(), coordinator);
            case "CLEAR_QUEUE" -> handleClearQueue(session, teamId, request, coordinator);
            case "TUTORIAL_CONTINUE", "TUTORIAL_RETRY" -> handleTutorial(session, request, state);
            default -> sendFailure(session, request.commandId(), "INVALID_MESSAGE_TYPE");
        }
    }

    /**
     * Converts and queues a batch. A command that cannot be read is refused together with the later commands
     * of the same bot in this batch; other bots keep theirs.
     */
    private void handleEnqueue(
            WebSocketSession session,
            String teamId,
            String batchId,
            List<BatchCommandMessage> items,
            MatchCoordinator coordinator
    ) throws IOException {
        if (batchId == null || batchId.isBlank() || items == null || items.isEmpty()
                || items.size() > coordinator.maxBatchCommands()) {
            sendFailure(session, batchId, "INVALID_BATCH");
            return;
        }
        MatchState state = coordinator.state();
        List<ActionCommand> commands = new ArrayList<>();
        List<Integer> indexes = new ArrayList<>();
        List<RejectionMessage> rejections = new ArrayList<>();
        Map<String, RejectionMessage> blocked = new LinkedHashMap<>();
        Map<String, Integer> droppedBySubject = new LinkedHashMap<>();
        for (int index = 0; index < items.size(); index++) {
            BatchCommandMessage item = items.get(index);
            String subject = subjectOf(item, teamId, state);
            if (blocked.containsKey(subject)) {
                droppedBySubject.merge(subject, 1, Integer::sum);
                continue;
            }
            try {
                commands.add(toCommand(item, teamId, state));
                indexes.add(index);
            } catch (IllegalArgumentException | NullPointerException exception) {
                String commandId = item == null || item.commandId() == null ? batchId + ":" + index : item.commandId();
                String action = item == null ? null : item.action();
                blocked.put(subject, RejectionMessage.onArrival(
                        batchId, index, commandId, subject, action, "INVALID_COMMAND", 0
                ));
            }
        }
        for (Map.Entry<String, RejectionMessage> entry : blocked.entrySet()) {
            RejectionMessage first = entry.getValue();
            rejections.add(RejectionMessage.onArrival(
                    batchId, first.index(), first.commandId(), first.subjectId(), first.action(), first.error(),
                    droppedBySubject.getOrDefault(entry.getKey(), 0)
            ));
        }

        MatchCoordinator.EnqueueResult result = coordinator.enqueue(teamId, batchId, commands);
        for (String subject : result.refusedSubjects()) {
            List<ActionCommand> share = commands.stream()
                    .filter(command -> CommandQueue.subjectOf(command).equals(subject))
                    .toList();
            ActionCommand first = share.getFirst();
            rejections.add(RejectionMessage.onArrival(
                    batchId, indexes.get(commands.indexOf(first)), first.commandId(), subject,
                    CommandRejection.actionOf(first), result.matchFinished() ? "MATCH_FINISHED" : "COMMAND_QUEUE_FULL",
                    share.size() - 1
            ));
        }
        rejections.sort(java.util.Comparator.comparing(RejectionMessage::index));
        send(session, CommandResultMessage.queued(
                state.matchId(), batchId, result.queuedCount(), rejections, state.revision(), state.eventSequence()
        ));
        if (result.queuedCount() > 0) {
            boolean resumed = tutorial(state.matchId()).map(TutorialDirector::onBatch).orElse(false);
            if (resumed) {
                broadcastSettings(state.matchId());
            } else {
                sendTeamState(state, teamId);
            }
        }
    }

    /** Continue or retry from the tutorial's floating message; only the tutorial's own player sends them. */
    private void handleTutorial(WebSocketSession session, ClientMessage request, MatchState state) throws IOException {
        TutorialDirector director = tutorial(state.matchId()).orElse(null);
        if (director == null) {
            sendFailure(session, request.commandId(), "INVALID_MESSAGE_TYPE");
            return;
        }
        boolean changed = "TUTORIAL_RETRY".equals(request.type()) ? director.onRetry() : director.onContinue();
        MatchState current = matchRegistry.require(state.matchId()).state();
        send(session, CommandResultMessage.success(
                current.matchId(), request.commandId(), current.revision(), current.eventSequence()
        ));
        if (changed) {
            broadcastSettings(current.matchId());
        }
    }

    private java.util.Optional<TutorialDirector> tutorial(String matchId) {
        return tutorialService == null ? java.util.Optional.empty() : tutorialService.find(matchId);
    }

    private void handleClearQueue(
            WebSocketSession session,
            String teamId,
            ClientMessage request,
            MatchCoordinator coordinator
    ) throws IOException {
        if (request.subjectId() == null || request.subjectId().isBlank()) {
            sendFailure(session, request.commandId(), "INVALID_COMMAND");
            return;
        }
        int removed = coordinator.clearQueue(teamId, request.subjectId());
        MatchState state = coordinator.state();
        send(session, CommandResultMessage.queued(
                state.matchId(), request.commandId(), removed, List.of(), state.revision(), state.eventSequence()
        ));
        if (removed > 0) {
            sendTeamState(state, teamId);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        sessions.remove(session);
        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    public synchronized void broadcastSimulationUpdate(QueueTickResult result) {
        if (!result.changed()) {
            return;
        }
        // A tick that only failed commands concerns just the teams that sent them.
        Set<String> rejectedTeams = new java.util.HashSet<>();
        result.rejections().forEach(rejection -> rejectedTeams.add(rejection.teamId()));
        broadcast(
                result.state(),
                session -> !result.events().isEmpty() || rejectedTeams.contains(teamId(session)),
                result.events(),
                result.rejections(),
                result.explosions()
        );
    }

    private ActionCommand toCommand(BatchCommandMessage request, String teamId, MatchState state) {
        requireText(request.commandId());
        requireText(request.action());
        if ("SPAWN".equals(request.action())) {
            return new SpawnCommand(
                    request.commandId(),
                    teamId,
                    spawnSource(request, teamId, state),
                    requireText(request.unitId()),
                    requireText(request.displayName()),
                    request.unitType() == null || request.unitType().isBlank()
                            ? "WORKER" : request.unitType().toUpperCase(java.util.Locale.ROOT),
                    Direction.valueOf(requireText(request.direction()))
            );
        }
        String unitId = request.unitId();
        if (unitId == null || unitId.isBlank()) {
            unitId = controlledUnitId(state, teamId);
        }
        return switch (request.action()) {
            case "MOVE" -> new MoveCommand(
                    request.commandId(), teamId, unitId, Direction.valueOf(requireText(request.direction()))
            );
            case "WAIT" -> new WaitCommand(request.commandId(), teamId, unitId);
            case "ATTACK" -> attack(request, teamId, unitId);
            case "HARVEST" -> new HarvestCommand(request.commandId(), teamId, unitId);
            case "BUILD" -> new BuildCommand(
                    request.commandId(), teamId, unitId, requireText(request.buildingId()),
                    BuildingType.valueOf(requireText(request.buildingType()).toUpperCase(java.util.Locale.ROOT)),
                    Direction.valueOf(requireText(request.direction()))
            );
            default -> throw new IllegalArgumentException("Unknown action");
        };
    }

    /** ATTACK with a direction, with a target cell, or with neither to hit the nearest enemy in range. */
    private AttackCommand attack(BatchCommandMessage request, String teamId, String unitId) {
        if (request.direction() != null && !request.direction().isBlank()) {
            return new AttackCommand(request.commandId(), teamId, unitId, Direction.valueOf(request.direction()));
        }
        if (request.targetX() != null || request.targetY() != null) {
            if (request.targetX() == null || request.targetY() == null) {
                throw new IllegalArgumentException("Target cell needs both targetX and targetY");
            }
            return new AttackCommand(request.commandId(), teamId, unitId,
                    new com.antcolonywars.core.Position(request.targetX(), request.targetY()));
        }
        return AttackCommand.nearest(request.commandId(), teamId, unitId);
    }

    /** The bot whose queue receives a command, resolved the same way even when the command cannot be read. */
    private String subjectOf(BatchCommandMessage request, String teamId, MatchState state) {
        if (request == null) {
            return "";
        }
        if ("SPAWN".equals(request.action())) {
            return spawnSource(request, teamId, state);
        }
        if (request.unitId() != null && !request.unitId().isBlank()) {
            return request.unitId();
        }
        try {
            return controlledUnitId(state, teamId);
        } catch (IllegalArgumentException exception) {
            return "";
        }
    }

    /** SPAWN without a source comes from the team's headquarters. */
    private String spawnSource(BatchCommandMessage request, String teamId, MatchState state) {
        if (request.sourceId() != null && !request.sourceId().isBlank()) {
            return request.sourceId();
        }
        return state.headquarters().stream()
                .filter(hq -> hq.teamId().equals(teamId) && hq.hp() > 0)
                .map(Headquarters::id)
                .findFirst()
                .orElse("");
    }

    private String controlledUnitId(MatchState state, String teamId) {
        return state.units().stream()
                .filter(unit -> unit.teamId().equals(teamId) && unit.hp() > 0)
                .map(Unit::id)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Team has no active unit"));
    }

    private String requireText(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Required text is missing");
        }
        return value;
    }

    private void sendFailure(WebSocketSession session, String commandId, String error) throws IOException {
        MatchState state = coordinator(session).state();
        send(session, CommandResultMessage.failure(
                state.matchId(),
                commandId,
                error,
                state.revision(),
                state.eventSequence()
        ));
    }

    /** Queue changes without a state change only concern the team that owns the queue. */
    private void sendTeamState(MatchState state, String teamId) {
        broadcast(state, session -> teamId.equals(teamId(session)), List.of(), List.of());
    }

    private void broadcast(
            MatchState state,
            java.util.function.Predicate<WebSocketSession> audience,
            List<GameEvent> events,
            List<CommandRejection> rejections
    ) {
        broadcast(state, audience, events, rejections, List.of());
    }

    /** explosions are the cells of the mines that blew up, shown to everybody: hidden mines included. */
    private void broadcast(
            MatchState state,
            java.util.function.Predicate<WebSocketSession> audience,
            List<GameEvent> events,
            List<CommandRejection> rejections,
            List<com.antcolonywars.core.Position> explosions
    ) {
        sessions.removeIf(session -> {
            if (!session.isOpen()) {
                return true;
            }
            if (!state.matchId().equals(session.getAttributes().get(TokenHandshakeInterceptor.MATCH_ID_ATTRIBUTE))
                    || !audience.test(session)) {
                return false;
            }
            try {
                sendState(session, state, events, rejections, false, explosions);
                return false;
            } catch (IOException | IllegalStateException exception) {
                // The socket closed after the isOpen check; drop it and keep serving the others.
                return true;
            }
        });
    }

    /** Sends the current state with the new speed to every viewer of the match. */
    public synchronized void broadcastSettings(String matchId) {
        broadcast(matchRegistry.require(matchId).state(), session -> true, List.of(), List.of());
    }

    /**
     * Every connection sees the stock, queues and failed commands of its own team only;
     * other teams, allies included, lose their stock, and players never see enemy mines.
     * Players see other factions only inside their faction's torchlight; spectators see the whole map.
     */
    private void sendState(
            WebSocketSession session,
            MatchState state,
            List<GameEvent> events,
            List<CommandRejection> rejections
    ) throws IOException {
        sendState(session, state, events, rejections, false, List.of());
    }

    /** withHistory adds the match's recent command log, for a viewer who has just connected. */
    private void sendState(
            WebSocketSession session,
            MatchState state,
            List<GameEvent> events,
            List<CommandRejection> rejections,
            boolean withHistory,
            List<com.antcolonywars.core.Position> explosions
    ) throws IOException {
        String viewerTeamId = teamId(session);
        Map<String, List<QueuedCommandView>> queues = new LinkedHashMap<>();
        if (viewerTeamId != null) {
            coordinator(session).pendingCommands(viewerTeamId).forEach((subject, commands) ->
                    queues.put(subject, commands.stream().map(QueuedCommandView::of).toList()));
        }
        List<RejectionMessage> ownRejections = rejections.stream()
                .filter(rejection -> rejection.teamId().equals(viewerTeamId))
                .map(RejectionMessage::onTurn)
                .toList();
        MatchCoordinator coordinator = coordinator(session);
        java.util.Set<String> hidden = new java.util.HashSet<>();
        java.util.Set<String> dimResources = java.util.Set.of();
        MatchState visible = state;
        boolean[][] lit = null;
        if (viewerTeamId != null && vision != null) {
            VisionFilter.View view = visionView(state, viewerTeamId);
            visible = view.state();
            lit = view.lit();
            hidden.addAll(view.hiddenIds());
            dimResources = view.dimResourceIds();
        }
        if (viewerTeamId != null) {
            String viewerFaction = factionOf(state, viewerTeamId);
            state.buildings().stream()
                    .filter(building -> building.type() == BuildingType.MINE
                            && !factionOf(state, building.teamId()).equals(viewerFaction))
                    .forEach(mine -> hidden.add(mine.id()));
        }
        // The tutorial keeps what lies outside its open area off the player's screen.
        Set<String> closed = tutorial(state.matchId()).map(director -> director.closedIds(state)).orElse(Set.of());
        hidden.addAll(closed);
        java.util.function.Predicate<GameEvent> shown = event -> !hidden.contains(event.unitId())
                && (event.targetId() == null || !hidden.contains(event.targetId()));
        List<GameEvent> visibleEvents = events.stream().filter(shown).toList();
        ObjectNode payload = objectMapper.valueToTree(StateUpdatedMessage.from(
                viewerTeamId, visible, visibleEvents, queues, ownRejections, coordinator.speed(),
                coordinator.maxUnitsPerTeam(), coordinator.moveTicks(), vision, coordinator.costs(),
                tutorial(state.matchId()).map(TutorialDirector::view).orElse(null)
        ));
        // Terrain is large on big maps and rarely changes: it goes out once per connection and again only when it
        // changes, such as when a tutorial step opens more of the map. A state without it keeps the last one.
        if (session.getAttributes().get(SENT_TERRAIN_ATTRIBUTE) == state.terrain()
                && payload.path("state") instanceof ObjectNode stateNode) {
            stateNode.remove("terrain");
        }
        session.getAttributes().put(SENT_TERRAIN_ATTRIBUTE, state.terrain());
        if (!explosions.isEmpty()) {
            payload.set("explosions", objectMapper.valueToTree(explosions));
        }
        if (lit != null) {
            // The page cannot work the light out itself: buildings the player has not seen also block it.
            payload.set("lit", objectMapper.valueToTree(VisionFilter.runs(lit)));
        }
        if (withHistory) {
            MatchCoordinator.Log log = coordinator.recentLog();
            ObjectNode history = payload.putObject("history");
            history.set("events", objectMapper.valueToTree(log.events().stream().filter(shown).toList()));
            history.set("rejections", objectMapper.valueToTree(log.rejections().stream()
                    .filter(rejection -> rejection.teamId().equals(viewerTeamId))
                    .map(RejectionMessage::onTurn)
                    .toList()));
        }
        if (!hidden.isEmpty() && payload.path("state").path("buildings") instanceof com.fasterxml.jackson.databind.node.ArrayNode buildings) {
            for (int index = buildings.size() - 1; index >= 0; index--) {
                if (hidden.contains(buildings.get(index).path("id").asText())) {
                    buildings.remove(index);
                }
            }
        }
        for (String list : List.of("units", "headquarters", "resourceNodes")) {
            if (!closed.isEmpty() && payload.path("state").path(list) instanceof com.fasterxml.jackson.databind.node.ArrayNode items) {
                for (int index = items.size() - 1; index >= 0; index--) {
                    if (closed.contains(items.get(index).path("id").asText())) {
                        items.remove(index);
                    }
                }
            }
        }
        for (JsonNode node : payload.path("state").path("resourceNodes")) {
            if (node instanceof ObjectNode resource && dimResources.contains(resource.path("id").asText())) {
                resource.remove("amount");
            }
        }
        for (JsonNode team : payload.path("state").path("teams")) {
            if (team instanceof ObjectNode node && !node.path("id").asText().equals(viewerTeamId)) {
                node.remove(List.of("wood", "meat", "sulfur"));
            }
        }
        send(session, payload);
    }

    private VisionFilter.View visionView(MatchState state, String viewerTeamId) {
        if (state != visionState) {
            visionState = state;
            visionViews.clear();
        }
        return visionViews.computeIfAbsent(VisionFilter.factionTeams(state, viewerTeamId),
                faction -> VisionFilter.apply(state, viewerTeamId, vision));
    }

    private String factionOf(MatchState state, String teamId) {
        return state.teams().stream()
                .filter(team -> team.id().equals(teamId))
                .map(com.antcolonywars.core.Team::factionId)
                .findFirst()
                .orElse(teamId);
    }

    private String teamId(WebSocketSession session) {
        return (String) session.getAttributes().get(TokenHandshakeInterceptor.TEAM_ID_ATTRIBUTE);
    }

    private void send(WebSocketSession session, Object payload) throws IOException {
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
    }

    private MatchCoordinator coordinator(WebSocketSession session) {
        String matchId = (String) session.getAttributes().get(TokenHandshakeInterceptor.MATCH_ID_ATTRIBUTE);
        return matchRegistry.require(matchId);
    }
}
