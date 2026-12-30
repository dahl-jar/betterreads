SET LOCAL lock_timeout = '5s';

LOCK TABLE app_user IN ACCESS EXCLUSIVE MODE;

ALTER TABLE user_book_interaction DROP CONSTRAINT user_book_interaction_user_id_fkey;

ALTER TABLE user_book_signal DROP CONSTRAINT user_book_signal_user_id_fkey;

ALTER TABLE user_recommendation DROP CONSTRAINT user_recommendation_user_id_fkey;

ALTER TABLE activity_event DROP CONSTRAINT activity_event_actor_user_id_fkey;
