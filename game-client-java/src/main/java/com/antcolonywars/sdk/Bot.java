package com.antcolonywars.sdk;

import com.antcolonywars.client.GameState;

public interface Bot {
    void select(String id);

    /** Direction 1 up, 2 right, 3 down, 4 left. */
    void go(int direction);

    /** Direction "up", "right", "down" or "left", in any case. */
    void go(String direction);

    /**
     * Attacks the nearest enemy in range, units before buildings; with nobody in range the bot stands still.
     * It never hits a bridge or a torch, and only a worker picks a rock: aim at those with hit(direction) or hit(x, y).
     */
    void hit();

    /** Attacks the nearest target in that direction; a rock there is broken only by a worker or a siege engine. */
    void hit(int direction);

    void hit(String direction);

    /** Attacks whatever stands on cell (x, y) when it is in range; only workers and siege engines can break a rock. */
    void hit(int x, int y);

    void mine();

    void build(String id, String type, int direction);

    void build(String id, String type, String direction);

    void spawn(String id, String type, int direction);

    void spawn(String id, String type, String direction);

    void stay();

    GameState state();
}
