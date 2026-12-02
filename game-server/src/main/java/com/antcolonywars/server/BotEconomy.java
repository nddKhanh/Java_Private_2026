package com.antcolonywars.server;

import com.antcolonywars.core.MatchState;
import com.antcolonywars.core.QueueTickResult;
import com.antcolonywars.core.ResourceNode;
import com.antcolonywars.core.ResourceType;
import com.antcolonywars.core.Team;
import com.antcolonywars.core.UnitType;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** The stock side of a match against the computer: what easier bots lose, and the help once the mines are spent. */
final class BotEconomy {
    /** Stock a team is kept at once the mines are spent, so the match always comes to an end. */
    private static final int ENDLESS_STOCK = 5_000;
    /** Ticks without anything harvested after which the mines left count as out of reach. */
    private static final int IDLE_MINES_TICKS = 800;

    private final MatchCoordinator coordinator;
    /** Level of each team the computer plays. */
    private final Map<String, BotDifficulty> bots;
    /** Hundredths of each resource still to be taken from each bot. */
    private final Map<String, Map<ResourceType, Integer>> owed = new HashMap<>();
    private long ticks;
    private int lastOre = -1;
    private int idleMines;
    /** Once on, it stays on. */
    private boolean endless;

    BotEconomy(MatchCoordinator coordinator, Map<String, BotDifficulty> bots) {
        this.coordinator = coordinator;
        this.bots = Map.copyOf(bots);
        bots.keySet().forEach(team -> owed.put(team, new EnumMap<>(ResourceType.class)));
    }

    void afterTick(QueueTickResult result) {
        ticks++;
        MatchState state = coordinator.state();
        int ore = state.resourceNodes().stream().mapToInt(ResourceNode::amount).sum();
        idleMines = ore == lastOre ? idleMines + 1 : 0;
        lastOre = ore;
        endless = endless || ore == 0 || idleMines >= IDLE_MINES_TICKS
                || state.headquarters().stream().filter(hq -> hq.hp() > 0).noneMatch(hq -> canStillHarvest(state, hq.teamId()));
        boolean lost = countLoss(result, state);
        if (endless || lost) {
            coordinator.updateState(this::settle);
        }
    }

    boolean endless() {
        return endless;
    }

    private boolean countLoss(QueueTickResult result, MatchState state) {
        if (endless) {
            return false;
        }
        int perHarvest = coordinator.rules().harvestAmount();
        result.events().stream()
                .filter(event -> "HARVEST".equals(event.action()) && bots.containsKey(event.actorTeamId()))
                .forEach(event -> state.resourceNodes().stream()
                        .filter(node -> node.id().equals(event.targetId())).findFirst()
                        .ifPresent(node -> owed.get(event.actorTeamId()).merge(node.type(),
                                perHarvest * bots.get(event.actorTeamId()).lossAt(ticks), Integer::sum)));
        return owed.values().stream().flatMap(team -> team.values().stream()).anyMatch(amount -> amount >= 100);
    }

    /** True while a team has a worker, or the meat to train one. */
    private boolean canStillHarvest(MatchState state, String teamId) {
        int workerMeat = coordinator.rules().unitCost(UnitType.WORKER).meat();
        return state.units().stream().anyMatch(unit -> unit.hp() > 0 && unit.teamId().equals(teamId)
                && UnitType.WORKER.name().equals(unit.type()))
                || state.teams().stream().anyMatch(team -> team.id().equals(teamId) && team.meat() >= workerMeat);
    }

    private MatchState settle(MatchState state) {
        return new MatchState(
                state.matchId(), state.setupId(), state.rulesVersion(), state.status(), state.winnerTeamId(),
                state.revision(), state.eventSequence(), state.simulationTick(), state.mapWidth(), state.mapHeight(),
                state.teams().stream().map(this::settle).toList(), state.units(), state.retiredUnitIds(),
                state.headquarters(), state.resourceNodes(), state.buildings(), state.projectiles(),
                state.processedCommandIds(), state.terrain()
        );
    }

    private Team settle(Team team) {
        if (Team.NEUTRAL_ID.equals(team.id())) {
            return team;
        }
        BotDifficulty bot = bots.get(team.id());
        if (endless && (bot == null || bot.endlessIncome == 0)) {
            return team.withStock(Math.max(team.wood(), ENDLESS_STOCK), Math.max(team.meat(), ENDLESS_STOCK),
                    Math.max(team.sulfur(), ENDLESS_STOCK));
        }
        if (endless) {
            int income = bot.endlessIncome;
            return team.withStock(grown(team.wood(), income), grown(team.meat(), income), grown(team.sulfur(), income));
        }
        return bot == null ? team : team.withStock(
                paid(team, team.wood(), ResourceType.WOOD), paid(team, team.meat(), ResourceType.MEAT),
                paid(team, team.sulfur(), ResourceType.SULFUR));
    }

    private static int grown(int stock, int income) {
        return Math.max(stock, Math.min(ENDLESS_STOCK, stock + income));
    }

    /** The stock after the whole units owed of a resource are taken. */
    private int paid(Team team, int stock, ResourceType type) {
        Map<ResourceType, Integer> debt = owed.get(team.id());
        int due = debt.getOrDefault(type, 0) / 100;
        debt.merge(type, -due * 100, Integer::sum);
        return Math.max(0, stock - due);
    }
}
