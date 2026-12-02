package com.antcolonywars.core;

public enum BuildingType {
    BARRACKS,
    TOWER,
    WALL,
    /** Built on a river cell only; units walk and shots fly over it, and only workers can tear it down. */
    BRIDGE,
    /** Hidden from enemy factions; explodes on the 3x3 area around it when any unit steps on it. */
    MINE,
    /**
     * Placed by the map script for the neutral team, never built. Blocks units and shots until a worker or a siege
     * engine aimed at it breaks it; it drops nothing.
     */
    ROCK,
    /**
     * A cheap light source. Units of every team walk through it; a unit of another faction stepping on it puts it
     * out, and a shot or hit aimed at it breaks it. Automatic attacks and towers leave it alone.
     */
    TORCH
}
