package com.antcolonywars.server;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LobbyTeamOrderTest {
    @Test
    void teamTenComesAfterTeamNine() {
        List<String> ids = new ArrayList<>(List.of("TEAM_10", "TEAM_2", "TEAM_1", "TEAM_9", "BLUE", "RED"));

        ids.sort(LobbyService::compareTeamIds);

        assertEquals(List.of("BLUE", "RED", "TEAM_1", "TEAM_2", "TEAM_9", "TEAM_10"), ids);
    }
}
