ALTER TABLE users ADD COLUMN username VARCHAR(255);
ALTER TABLE users ADD COLUMN password_hash VARCHAR(255);
ALTER TABLE users ADD COLUMN role VARCHAR(50) NOT NULL DEFAULT 'user';

UPDATE users
SET username = CONCAT('user_', id),
    password_hash = 'migrated-placeholder'
WHERE username IS NULL;

ALTER TABLE users ALTER COLUMN username SET NOT NULL;
ALTER TABLE users ALTER COLUMN password_hash SET NOT NULL;
ALTER TABLE users ADD CONSTRAINT uq_users_username UNIQUE (username);

ALTER TABLE categories ADD COLUMN is_global BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE categories ADD COLUMN user_id BIGINT REFERENCES users(id) ON DELETE CASCADE;
