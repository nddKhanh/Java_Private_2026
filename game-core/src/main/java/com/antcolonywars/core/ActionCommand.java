package com.antcolonywars.core;

public sealed interface ActionCommand extends GameCommand permits MoveCommand, WaitCommand, AttackCommand, SpawnCommand,
        HarvestCommand, AutoHarvestCommand, BuildCommand, TickCommand, CompleteCommand, InvalidActionCommand {
    String actorTeamId();

    String unitId();
}
