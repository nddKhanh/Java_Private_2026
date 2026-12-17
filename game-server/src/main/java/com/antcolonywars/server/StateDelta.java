package com.antcolonywars.server;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What changed between two state messages of one connection; game-web/src/stateDelta.ts puts it back together.
 * set holds new values and gone the names that disappeared. Inside state, lists holds the items of a list by id:
 * put has the changed fields of an item, with "-" naming fields it lost, or a whole new item at the end.
 * Inside queues, cut says how many commands left the front of a bot's queue.
 */
final class StateDelta {
    /** Lists of the state whose items carry an id. */
    private static final Set<String> ID_LISTS = Set.of("teams", "units", "headquarters", "resourceNodes", "buildings", "projectiles");
    private static final String LOST_FIELDS = "-";

    private StateDelta() {
    }

    static ObjectNode between(ObjectNode last, ObjectNode next) {
        ObjectNode delta = object();
        delta.put("type", "STATE_DELTA");
        delta.set("schemaVersion", next.get("schemaVersion"));
        delta.set("revision", next.get("revision"));
        fields(last, next, delta, Set.of("state", "queues"));
        if (last.get("state") instanceof ObjectNode lastState && next.get("state") instanceof ObjectNode nextState) {
            delta.set("state", state(lastState, nextState));
        }
        if (last.get("queues") instanceof ObjectNode lastQueues && next.get("queues") instanceof ObjectNode nextQueues) {
            delta.set("queues", queues(lastQueues, nextQueues));
        }
        return delta;
    }

    private static ObjectNode state(ObjectNode last, ObjectNode next) {
        ObjectNode patch = object();
        ObjectNode lists = object();
        ObjectNode whole = object();
        for (String name : ID_LISTS) {
            if (last.get(name) instanceof ArrayNode before && next.get(name) instanceof ArrayNode after && !before.equals(after)) {
                ObjectNode list = list(before, after);
                if (list == null) {
                    whole.set(name, after);
                } else {
                    lists.set(name, list);
                }
            }
        }
        fields(last, next, patch, ID_LISTS);
        if (!whole.isEmpty()) {
            patch.withObjectProperty("set").setAll(whole);
        }
        if (!lists.isEmpty()) {
            patch.set("lists", lists);
        }
        return patch;
    }

    private static ObjectNode queues(ObjectNode last, ObjectNode next) {
        ObjectNode patch = object();
        ObjectNode cut = object();
        for (Map.Entry<String, JsonNode> queue : next.properties()) {
            int removed = cutFromFront(last.get(queue.getKey()), queue.getValue());
            if (removed > 0) {
                cut.put(queue.getKey(), removed);
            }
        }
        List<String> handled = new ArrayList<>();
        cut.fieldNames().forEachRemaining(handled::add);
        fields(last, next, patch, Set.copyOf(handled));
        if (!cut.isEmpty()) {
            patch.set("cut", cut);
        }
        return patch;
    }

    /** How many items left the front when nothing else changed, else 0. */
    private static int cutFromFront(JsonNode last, JsonNode next) {
        if (last == null || last.size() <= next.size()) {
            return 0;
        }
        int removed = last.size() - next.size();
        for (int index = 0; index < next.size(); index++) {
            if (!next.get(index).equals(last.get(index + removed))) {
                return 0;
            }
        }
        return removed;
    }

    private static void fields(ObjectNode last, ObjectNode next, ObjectNode patch, Set<String> except) {
        ObjectNode set = object();
        ArrayNode gone = JsonNodeFactory.instance.arrayNode();
        for (Map.Entry<String, JsonNode> field : next.properties()) {
            if (!except.contains(field.getKey()) && !field.getValue().equals(last.get(field.getKey()))) {
                set.set(field.getKey(), field.getValue());
            }
        }
        for (Map.Entry<String, JsonNode> field : last.properties()) {
            // A state without terrain means it has not changed.
            if (!except.contains(field.getKey()) && !next.has(field.getKey()) && !field.getKey().equals("terrain")) {
                gone.add(field.getKey());
            }
        }
        if (!set.isEmpty()) {
            patch.set("set", set);
        }
        if (!gone.isEmpty()) {
            patch.set("gone", gone);
        }
    }

    /** Null when the items that stay changed places or a new one is not at the end. */
    private static ObjectNode list(ArrayNode last, ArrayNode next) {
        Map<String, JsonNode> before = byId(last);
        Map<String, JsonNode> after = byId(next);
        if (before.size() != last.size() || after.size() != next.size()) {
            return null;
        }
        List<String> order = new ArrayList<>(before.keySet());
        order.removeIf(id -> !after.containsKey(id));
        after.keySet().stream().filter(id -> !before.containsKey(id)).forEach(order::add);
        if (!order.equals(new ArrayList<>(after.keySet()))) {
            return null;
        }
        ObjectNode patch = object();
        ArrayNode put = JsonNodeFactory.instance.arrayNode();
        ArrayNode gone = JsonNodeFactory.instance.arrayNode();
        after.forEach((id, item) -> {
            JsonNode old = before.get(id);
            if (old == null) {
                put.add(item);
            } else if (!old.equals(item)) {
                put.add(item(old, item));
            }
        });
        before.keySet().stream().filter(id -> !after.containsKey(id)).forEach(gone::add);
        if (!put.isEmpty()) {
            patch.set("put", put);
        }
        if (!gone.isEmpty()) {
            patch.set("gone", gone);
        }
        return patch;
    }

    private static ObjectNode item(JsonNode old, JsonNode item) {
        ObjectNode changed = object();
        changed.set("id", item.get("id"));
        for (Map.Entry<String, JsonNode> field : item.properties()) {
            if (!field.getValue().equals(old.get(field.getKey()))) {
                changed.set(field.getKey(), field.getValue());
            }
        }
        for (Map.Entry<String, JsonNode> field : old.properties()) {
            if (!item.has(field.getKey())) {
                changed.withArrayProperty(LOST_FIELDS).add(field.getKey());
            }
        }
        return changed;
    }

    private static Map<String, JsonNode> byId(ArrayNode items) {
        Map<String, JsonNode> byId = new LinkedHashMap<>();
        items.forEach(item -> byId.put(item.path("id").asText(), item));
        return byId;
    }

    private static ObjectNode object() {
        return JsonNodeFactory.instance.objectNode();
    }
}
