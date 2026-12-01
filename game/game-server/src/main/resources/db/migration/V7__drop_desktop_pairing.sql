DROP INDEX uq_game_lobby_member_control_token;

ALTER TABLE game_lobby_member DROP COLUMN control_token_hash;

DROP INDEX uq_game_lobby_pairing_key;

ALTER TABLE game_lobby DROP COLUMN pairing_key;
