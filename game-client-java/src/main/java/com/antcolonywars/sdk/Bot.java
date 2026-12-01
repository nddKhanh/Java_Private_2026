package com.antcolonywars.sdk;

import com.antcolonywars.client.GameState;

public interface Bot {
    void select(String id);

    void go(int direction);

    /** Attacks the nearest enemy in range, units before buildings; with nobody in range the bot stands still. */
    void hit();

    void hit(int direction);

    /** Attacks whatever stands on cell (x, y) when it is in range. */
    void hit(int x, int y);

    void mine();

    void build(String id, String type, int direction);

    void spawn(String id, String type, int direction);

    void stay();

    GameState state();
}
