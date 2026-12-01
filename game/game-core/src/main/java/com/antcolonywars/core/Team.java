package com.antcolonywars.core;

import java.util.Objects;

public record Team(String id, String displayName, String color, String factionId, int wood, int meat, int sulfur) {
    /** Team and faction of neutral units such as bosses; no player joins it. */
    public static final String NEUTRAL_ID = "NEUTRAL";

    public Team {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(color, "color");
        factionId = factionId == null || factionId.isBlank() ? id : factionId;
        if (wood < 0 || meat < 0 || sulfur < 0) {
            throw new IllegalArgumentException("Team resources cannot be negative");
        }
    }

    public Team(String id, String displayName, String color, String factionId, int wood, int meat) {
        this(id, displayName, color, factionId, wood, meat, 0);
    }

    public Team(String id, String displayName, String color) {
        this(id, displayName, color, id, 0, 0, 0);
    }

    public Team(String id, String displayName, String color, String factionId) {
        this(id, displayName, color, factionId, 0, 0, 0);
    }

    public Team withStock(int nextWood, int nextMeat) {
        return withStock(nextWood, nextMeat, sulfur);
    }

    public Team withStock(int nextWood, int nextMeat, int nextSulfur) {
        return new Team(id, displayName, color, factionId, nextWood, nextMeat, nextSulfur);
    }

    public Team gain(ResourceType type, int quantity) {
        return switch (type) {
            case WOOD -> withStock(wood + quantity, meat, sulfur);
            case MEAT -> withStock(wood, meat + quantity, sulfur);
            case SULFUR -> withStock(wood, meat, sulfur + quantity);
        };
    }

    public Team spend(Cost cost) {
        return withStock(wood - cost.wood(), meat - cost.meat(), sulfur - cost.sulfur());
    }
}
