package com.antcolonywars.core;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Balance values of a match; every number comes from the server rules file.
 * projectileCellsPerTick is how many cells of its path a shot covers in one tick.
 */
public record RuleSet(
        String version,
        int maxUnitsPerTeam,
        int startingWood,
        int startingMeat,
        int harvestAmount,
        int harvestRange,
        int headquartersHp,
        Map<UnitType, UnitStats> units,
        Map<BuildingType, BuildingStats> buildings,
        TowerStats tower,
        CommandLimits commands,
        BossRules boss,
        int harvestTicks,
        int projectileCellsPerTick
) {
    public RuleSet {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(tower, "tower");
        Objects.requireNonNull(commands, "commands");
        boss = boss == null ? new BossRules(3, 2) : boss;
        harvestTicks = Math.max(1, harvestTicks);
        projectileCellsPerTick = Math.max(1, projectileCellsPerTick);
        if (maxUnitsPerTeam <= 0) {
            throw new IllegalArgumentException("Unit limit must be positive");
        }
        if (startingWood < 0 || startingMeat < 0 || harvestAmount <= 0 || harvestRange < 0 || headquartersHp <= 0) {
            throw new IllegalArgumentException("Invalid economy or headquarters rule");
        }
        units = complete(units, UnitType.class, "unit");
        buildings = complete(buildings, BuildingType.class, "building");
    }

    /** Shots that move one cell per tick. */
    public RuleSet(
            String version, int maxUnitsPerTeam, int startingWood, int startingMeat, int harvestAmount,
            int harvestRange, int headquartersHp, Map<UnitType, UnitStats> units,
            Map<BuildingType, BuildingStats> buildings, TowerStats tower, CommandLimits commands, BossRules boss,
            int harvestTicks
    ) {
        this(version, maxUnitsPerTeam, startingWood, startingMeat, harvestAmount, harvestRange, headquartersHp, units,
                buildings, tower, commands, boss, harvestTicks, 1);
    }

    /** Uniform stats for tests: SIEGE adds 1 damage and a 2x2 footprint, RANGED adds 1 range. */
    public RuleSet(
            String version, int attackDamage, int attackRange, int maxUnitsPerTeam, int spawnedUnitHp,
            int startingWood, int startingMeat, int harvestAmount, int harvestRange, int barracksCost,
            int towerCost, int wallCost, int buildingHp, int towerCooldownTicks, int workerCost, int meleeCost,
            int rangedCost, int siegeMeatCost, int siegeWoodCost
    ) {
        this(version, maxUnitsPerTeam, startingWood, startingMeat, harvestAmount, harvestRange, 3,
                Map.of(
                        UnitType.WORKER, new UnitStats(spawnedUnitHp, attackDamage, attackRange, workerCost, 0, 1, 1, 1, 1, 1),
                        UnitType.MELEE, new UnitStats(spawnedUnitHp, attackDamage, attackRange, meleeCost, 0, 1, 1, 1, 1, 1),
                        UnitType.RANGED, new UnitStats(
                                spawnedUnitHp, attackDamage, attackRange + 1, rangedCost, 0, 1, 1, 1, 1, 1),
                        UnitType.SIEGE, new UnitStats(
                                spawnedUnitHp, attackDamage + 1, attackRange, siegeMeatCost, siegeWoodCost, 2, 1, 1, 1, 1),
                        UnitType.BOSS, new UnitStats(20, 3, 1, 0, 0, 2, 1, 1, 1, 1)
                ),
                Map.of(
                        BuildingType.BARRACKS, new BuildingStats(buildingHp, barracksCost, 0, 0, 1),
                        BuildingType.TOWER, new BuildingStats(buildingHp, towerCost, 0, 0, 1),
                        BuildingType.WALL, new BuildingStats(buildingHp, wallCost, 0, 0, 1),
                        BuildingType.BRIDGE, new BuildingStats(buildingHp, wallCost, 0, 0, 1),
                        BuildingType.MINE, new BuildingStats(1, wallCost, 2, 0, 1),
                        BuildingType.ROCK, new BuildingStats(6, 0, 0, 0, 1),
                        BuildingType.TORCH, new BuildingStats(1, wallCost, 0, 0, 1)
                ),
                new TowerStats(1, 5, towerCooldownTicks), new CommandLimits(40, 256), null, 1);
    }

    public RuleSet(
            String version, int attackDamage, int attackRange, int maxUnitsPerTeam, int spawnedUnitHp,
            int startingResources, int harvestAmount, int harvestRange, int barracksCost, int towerCost,
            int wallCost, int buildingHp, int towerCooldownTicks
    ) {
        this(version, attackDamage, attackRange, maxUnitsPerTeam, spawnedUnitHp, startingResources,
                startingResources, harvestAmount, harvestRange, barracksCost, towerCost, wallCost, buildingHp,
                towerCooldownTicks, 0, 0, 0, 0, 0);
    }

    public RuleSet(String version, int attackDamage, int attackRange) {
        this(version, attackDamage, attackRange, 5, 3, 0, 3, 0, 3, 2, 1, 5, 4);
    }

    public RuleSet(String version, int attackDamage, int attackRange, int maxUnitsPerTeam, int spawnedUnitHp) {
        this(version, attackDamage, attackRange, maxUnitsPerTeam, spawnedUnitHp, 0, 3, 0, 3, 2, 1, 5, 4);
    }

    public static RuleSet mvp() {
        return new RuleSet("r2-1", 1, 1, 5, 3, 0, 3, 0, 3, 2, 1, 5, 4);
    }

    /** The same rules with another unit limit. */
    public RuleSet withMaxUnits(int limit) {
        return new RuleSet(version, limit, startingWood, startingMeat, harvestAmount, harvestRange, headquartersHp,
                units, buildings, tower, commands, boss, harvestTicks, projectileCellsPerTick);
    }

    public UnitStats unit(UnitType unitType) {
        return units.get(unitType);
    }

    public UnitStats unit(String unitType) {
        return unit(UnitType.valueOf(unitType));
    }

    public BuildingStats building(BuildingType buildingType) {
        return buildings.get(buildingType);
    }

    public Cost unitCost(UnitType unitType) {
        UnitStats stats = unit(unitType);
        return new Cost(stats.woodCost(), stats.meatCost());
    }

    public Cost buildingCost(BuildingType buildingType) {
        BuildingStats stats = building(buildingType);
        return new Cost(stats.woodCost(), 0, stats.sulfurCost());
    }

    public int attackDamageFor(String unitType) {
        return unit(unitType).damage();
    }

    public int attackRangeFor(String unitType) {
        return unit(unitType).range();
    }

    private static <K extends Enum<K>, V> Map<K, V> complete(Map<K, V> values, Class<K> type, String kind) {
        Objects.requireNonNull(values, kind + "s");
        Map<K, V> copy = new EnumMap<>(type);
        for (K key : type.getEnumConstants()) {
            V value = values.get(key);
            if (value == null) {
                throw new IllegalArgumentException("Missing " + kind + " stats: " + key);
            }
            copy.put(key, value);
        }
        return Map.copyOf(copy);
    }

    /**
     * Stats of one unit type; size is the side of its square footprint.
     * moveTicks, attackTicks and trainTicks are the ticks a MOVE, an ATTACK and the training at its source take;
     * buildingBonus multiplies its damage on buildings and headquarters. Zero means 1.
     */
    public record UnitStats(
            int hp, int damage, int range, int meatCost, int woodCost, int size,
            int moveTicks, int attackTicks, int trainTicks, int buildingBonus
    ) {
        public UnitStats {
            if (hp <= 0 || damage <= 0 || range <= 0 || meatCost < 0 || woodCost < 0 || size <= 0) {
                throw new IllegalArgumentException("Invalid unit stats");
            }
            moveTicks = Math.max(1, moveTicks);
            attackTicks = Math.max(1, attackTicks);
            trainTicks = Math.max(1, trainTicks);
            buildingBonus = Math.max(1, buildingBonus);
        }
    }

    /**
     * damage is only read for MINE: what its explosion deals to each object in the 3x3 area.
     * woodCost may be 0 only for ROCK, which nobody builds.
     * buildTicks is how long construction takes; zero means 1.
     */
    public record BuildingStats(int hp, int woodCost, int damage, int sulfurCost, int buildTicks) {
        public BuildingStats {
            if (hp <= 0 || woodCost < 0 || damage < 0 || sulfurCost < 0) {
                throw new IllegalArgumentException("Invalid building stats");
            }
            buildTicks = Math.max(1, buildTicks);
        }

        /** HP of the scaffold placed when construction starts. */
        public int scaffoldHp() {
            return Math.max(1, hp / 5);
        }
    }

    /** maxPerBot: pending commands one bot may hold; maxPerBatch: commands accepted in one batch. */
    public record CommandLimits(int maxPerBot, int maxPerBatch) {
        public CommandLimits {
            if (maxPerBot <= 0 || maxPerBatch <= 0) {
                throw new IllegalArgumentException("Invalid command limits");
            }
        }
    }

    /**
     * aggroRange: cells around a boss in which a unit makes it chase and attack;
     * ticksPerAction: simulation ticks between two actions of a boss, so 2 is half the speed of other bots.
     */
    public record BossRules(int aggroRange, int ticksPerAction) {
        public BossRules {
            if (aggroRange <= 0 || ticksPerAction <= 0) {
                throw new IllegalArgumentException("Invalid boss rules");
            }
        }
    }

    public record TowerStats(int damage, int range, int cooldownTicks) {
        public TowerStats {
            if (damage <= 0 || range <= 0 || cooldownTicks <= 0) {
                throw new IllegalArgumentException("Invalid tower stats");
            }
        }
    }
}
