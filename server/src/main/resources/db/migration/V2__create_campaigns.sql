-- Campaigns are owned by a user. Deleting the user keeps their campaigns, with
-- no owner (owner_id set to NULL).

CREATE TABLE campaigns (
    id          UUID         PRIMARY KEY,
    owner_id    UUID,
    name        VARCHAR(100) NOT NULL,
    description TEXT         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT campaigns_owner_id_fkey
        FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX campaigns_owner_id_idx ON campaigns (owner_id);
