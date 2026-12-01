package com.antcolonywars.sdk;

import com.antcolonywars.client.GameState;

public interface Bot {
    void select(String id);

    /** Direction 1 up, 2 right, 3 down, 4 left. */
    void go(int direction);

    /** Direction "up", "right", "down" or "left", in any case. */
    void go(String direction);

    /** Attacks the nearest enemy in range, units before buildings; with nobody in range the bot stands still. */
    void hit();

    void hit(int direction);

    void hit(String direction);

    /** Attacks whatever stands on cell (x, y) when it is in range. */
    void hit(int x, int y);

    void mine();

    void build(String id, String type, int direction);

    void build(String id, String type, String direction);

    void spawn(String id, String type, int direction);

    void spawn(String id, String type, String direction);

    void stay();

    GameState state();
}
