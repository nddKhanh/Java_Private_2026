-- The team a spectator played for until its headquarters fell; they see only its allies' light while those fight on.
ALTER TABLE game_lobby_member ADD COLUMN lost_team_id VARCHAR(32);
