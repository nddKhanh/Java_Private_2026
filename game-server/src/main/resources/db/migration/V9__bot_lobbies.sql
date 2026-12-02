-- A bot lobby plays on the maps of the matches against bots; a team with a bot level is played by the computer.
ALTER TABLE game_lobby ADD COLUMN bot_lobby BOOLEAN DEFAULT FALSE NOT NULL;

ALTER TABLE game_lobby_team ADD COLUMN bot_level VARCHAR(8);
