package com.antcolonywars.sdk;

import com.antcolonywars.bot.GameBot;
import com.antcolonywars.client.BuildingType;
import com.antcolonywars.client.Direction;
import com.antcolonywars.client.GameState;
import com.antcolonywars.core.UnitType;

import java.util.Locale;
import java.util.Objects;

public final class BotAdapter implements Bot {
    private final GameBot delegate;
    private String selectedId;

    public BotAdapter(GameBot delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public void select(String id) {
        selectedId = requireText(id, "id");
        delegate.selectUnit(selectedId);
    }

    @Override
    public void go(int direction) {
        delegate.move(direction(direction));
    }

    @Override
    public void go(String direction) {
        delegate.move(direction(direction));
    }

    @Override
    public void hit() {
        delegate.attackNearest();
    }

    @Override
    public void hit(int direction) {
        delegate.attack(direction(direction));
    }

    @Override
    public void hit(String direction) {
        delegate.attack(direction(direction));
    }

    @Override
    public void hit(int x, int y) {
        delegate.attackAt(x, y);
    }

    @Override
    public void mine() {
        delegate.mine();
    }

    @Override
    public void harvest() {
        delegate.harvest();
    }

    @Override
    public void build(String id, String type, int direction) {
        build(id, type, direction(direction));
    }

    @Override
    public void build(String id, String type, String direction) {
        build(id, type, direction(direction));
    }

    @Override
    public void spawn(String id, String type, int direction) {
        spawn(id, type, direction(direction));
    }

    @Override
    public void spawn(String id, String type, String direction) {
        spawn(id, type, direction(direction));
    }

    private void build(String id, String type, Direction direction) {
        delegate.build(
                requireText(id, "id"),
                BuildingType.valueOf(requireText(type, "type").toUpperCase(Locale.ROOT)),
                direction
        );
    }

    private void spawn(String id, String type, Direction direction) {
        String sourceId = requireText(selectedId, "công trình sản xuất");
        String unitId = requireText(id, "id");
        UnitType unitType = UnitType.valueOf(requireText(type, "type").toUpperCase(Locale.ROOT));
        delegate.spawn(sourceId, unitId, unitId, unitType, direction);
    }

    @Override
    public void stay() {
        delegate.waitTurn();
    }

    @Override
    public GameState state() {
        return delegate.getLatestState();
    }

    private static Direction direction(int value) {
        return switch (value) {
            case 1 -> Direction.UP;
            case 2 -> Direction.RIGHT;
            case 3 -> Direction.DOWN;
            case 4 -> Direction.LEFT;
            default -> throw new IllegalArgumentException("Hướng phải là 1, 2, 3 hoặc 4");
        };
    }

    private static Direction direction(String value) {
        return switch (requireText(value, "hướng").trim().toLowerCase(Locale.ROOT)) {
            case "up" -> Direction.UP;
            case "right" -> Direction.RIGHT;
            case "down" -> Direction.DOWN;
            case "left" -> Direction.LEFT;
            default -> throw new IllegalArgumentException(
                    "Hướng phải là \"up\", \"right\", \"down\" hoặc \"left\", không phải \"" + value + "\"");
        };
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Thiếu " + name);
        }
        return value;
    }
}
