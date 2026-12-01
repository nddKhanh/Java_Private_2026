package com.antcolonywars.core;

public record Cost(int wood, int meat, int sulfur) {
    public Cost {
        if (wood < 0 || meat < 0 || sulfur < 0) {
            throw new IllegalArgumentException("Cost cannot be negative");
        }
    }

    public Cost(int wood, int meat) {
        this(wood, meat, 0);
    }

    public boolean affordableBy(Team team) {
        return team.wood() >= wood && team.meat() >= meat && team.sulfur() >= sulfur;
    }
}
