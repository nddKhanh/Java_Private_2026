package com.antcolonywars.core;

public enum BuildingType {
    BARRACKS,
    TOWER,
    WALL,
    /** Built on a river cell only; units walk and shots fly over it, and only workers can tear it down. */
    BRIDGE,
    /** Hidden from enemy factions; explodes on the 3x3 area around it when any unit steps on it. */
    MINE
}
