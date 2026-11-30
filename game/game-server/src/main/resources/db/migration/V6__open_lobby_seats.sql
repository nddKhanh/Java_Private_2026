-- A member without a team watches the match from the spectator seats.
ALTER TABLE game_lobby_member ALTER COLUMN team_id SET NULL;
ALTER TABLE game_lobby_member ADD CONSTRAINT fk_game_lobby_member_lobby FOREIGN KEY (match_code)
    REFERENCES game_lobby(match_code) ON DELETE CASCADE;

ALTER TABLE game_lobby_team DROP CONSTRAINT uq_game_lobby_team_token;
ALTER TABLE game_lobby_team DROP COLUMN team_token;
