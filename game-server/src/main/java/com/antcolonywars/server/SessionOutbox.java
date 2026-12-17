package com.antcolonywars.server;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Executor;

/**
 * Sends to one connection away from the match, so a slow viewer delays nobody else.
 * At most one message is in flight; states that wait behind it merge into the newest one.
 * A connection that stays stuck past the container's send timeout is closed, and the page reconnects by itself.
 */
final class SessionOutbox {
    /** Answers waiting for a client that keeps asking without reading. */
    private static final int MAX_WAITING_RESULTS = 256;
    /** Things that happened once: a state that replaces an unsent one must still carry them. */
    private static final List<String> ONCE_LISTS = List.of("events", "rejections", "explosions");

    private final WebSocketSession session;
    private final ObjectMapper objectMapper;
    private final Executor executor;
    /** Whether the client takes what changed since the last state instead of the whole state. */
    private final boolean delta;
    private final Queue<Object> results = new ArrayDeque<>();
    private ObjectNode state;
    /** The last state sent, kept for the next delta; only the sending task touches it. */
    private ObjectNode sent;
    private boolean sending;
    private boolean closed;

    SessionOutbox(WebSocketSession session, ObjectMapper objectMapper, Executor executor, boolean delta) {
        this.session = session;
        this.objectMapper = objectMapper;
        this.executor = executor;
        this.delta = delta;
    }

    synchronized void addResult(Object result) {
        if (closed) {
            return;
        }
        if (results.size() >= MAX_WAITING_RESULTS) {
            closed = true;
            results.clear();
            state = null;
            executor.execute(this::close);
            return;
        }
        results.add(result);
        startSending();
    }

    /** The caller hands the node over and must not change it afterwards. */
    synchronized void addState(ObjectNode next) {
        if (closed) {
            return;
        }
        if (state != null) {
            carryOver(state, next);
        }
        state = next;
        startSending();
    }

    private static void carryOver(ObjectNode unsent, ObjectNode next) {
        for (String name : ONCE_LISTS) {
            if (unsent.get(name) instanceof ArrayNode earlier && !earlier.isEmpty()) {
                ArrayNode all = earlier.deepCopy();
                if (next.get(name) instanceof ArrayNode later) {
                    all.addAll(later);
                }
                next.set(name, all);
            }
        }
        if (unsent.has("defeatedTeamId") && !next.has("defeatedTeamId")) {
            next.set("defeatedTeamId", unsent.get("defeatedTeamId"));
        }
        JsonNode terrain = unsent.path("state").get("terrain");
        if (terrain != null && next.get("state") instanceof ObjectNode nextState && !nextState.has("terrain")) {
            nextState.set("terrain", terrain);
        }
    }

    private void startSending() {
        if (!sending) {
            sending = true;
            executor.execute(this::sendAll);
        }
    }

    private void sendAll() {
        try {
            for (Object next = take(); next != null; next = take()) {
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(toSend(next))));
            }
        } catch (IOException | RuntimeException exception) {
            synchronized (this) {
                closed = true;
                results.clear();
                state = null;
            }
            close();
        }
    }

    private Object toSend(Object next) {
        if (!delta || !(next instanceof ObjectNode nextState)) {
            return next;
        }
        ObjectNode last = sent;
        sent = nextState;
        return last == null ? nextState : StateDelta.between(last, nextState);
    }

    private synchronized Object take() {
        Object next = results.poll();
        if (next == null) {
            next = state;
            state = null;
        }
        sending = next != null;
        return next;
    }

    private void close() {
        try {
            session.close(CloseStatus.SESSION_NOT_RELIABLE);
        } catch (IOException | RuntimeException ignored) {
            // Already gone.
        }
    }
}
