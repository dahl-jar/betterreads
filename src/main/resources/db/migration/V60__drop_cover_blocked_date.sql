SET LOCAL lock_timeout = '5s';

ALTER TABLE cover_blocked DROP COLUMN blocked_at;
