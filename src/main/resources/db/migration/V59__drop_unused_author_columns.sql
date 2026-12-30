SET LOCAL lock_timeout = '5s';

ALTER TABLE author
    DROP COLUMN birth_date,
    DROP COLUMN photo_id;
