package com.antcolonywars.server;

import com.antcolonywars.core.Building;
import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.Team;

import java.util.List;
import java.util.Objects;

/**
 * The end of a match against the computer, so it always finishes: DELAY_TICKS after the mines are spent, walls and
 * towers fall, barracks crumble within CRUMBLE_TICKS and the whole map is lit for everyone.
 * Buildings put up afterwards go the same way; headquarters are not touched.
 */
final class BotCollapse {
    static final int DELAY_TICKS = 300;
    static final int CRUMBLE_TICKS = 10;

    private final MatchCoordinator coordinator;
    private long spentTicks;
    private boolean on;

    BotCollapse(MatchCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    void afterTick(boolean minesSpent) {
        if (!on && minesSpent && ++spentTicks >= DELAY_TICKS) {
            on = true;
            coordinator.setAllLit(true);
        }
        if (on) {
            coordinator.updateState(BotCollapse::crumble);
        }
    }

    boolean on() {
        return on;
    }

    private static MatchState crumble(MatchState state) {
        List<Building> buildings = state.buildings().stream()
                .map(BotCollapse::crumble)
                .filter(Objects::nonNull)
                .toList();
        return new MatchState(
                state.matchId(), state.setupId(), state.rulesVersion(), state.status(), state.winnerTeamId(),
                state.revision(), state.eventSequence(), state.simulationTick(), state.mapWidth(), state.mapHeight(),
                state.teams(), state.units(), state.retiredUnitIds(), state.headquarters(), state.resourceNodes(),
                buildings, state.projectiles(), state.processedCommandIds(), state.terrain()
        );
    }

    /** The building after one tick of collapse, or null once it has fallen. */
    private static Building crumble(Building building) {
        if (Team.NEUTRAL_ID.equals(building.teamId())) {
            return building;
        }
        return switch (building.type()) {
            case WALL, TOWER -> null;
            case BARRACKS -> {
                Building worn = building.takeDamage(Math.ceilDiv(building.maxHp(), CRUMBLE_TICKS));
                yield worn.hp() == 0 ? null : worn;
            }
            default -> building;
        };
    }
}
