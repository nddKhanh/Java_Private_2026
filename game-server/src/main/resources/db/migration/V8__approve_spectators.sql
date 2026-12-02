-- A spectator sees the whole map only after the match owner approves them.
ALTER TABLE game_lobby_member ADD COLUMN spectator_approved BOOLEAN DEFAULT FALSE NOT NULL;
