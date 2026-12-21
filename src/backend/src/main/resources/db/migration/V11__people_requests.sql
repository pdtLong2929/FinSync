-- A null group identifies a friendship. Group invites are addressed to one account.
CREATE TABLE people_requests (
    id uuid PRIMARY KEY,
    sender_id uuid NOT NULL REFERENCES users(id),
    recipient_id uuid NOT NULL REFERENCES users(id),
    group_id uuid REFERENCES groups(id) ON DELETE CASCADE,
    accepted boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    CHECK (sender_id <> recipient_id),
    CHECK (group_id IS NULL OR NOT accepted)
);
CREATE UNIQUE INDEX friendship_pair ON people_requests
    (least(sender_id, recipient_id), greatest(sender_id, recipient_id)) WHERE group_id IS NULL;
CREATE UNIQUE INDEX group_recipient ON people_requests(group_id, recipient_id) WHERE group_id IS NOT NULL;
CREATE INDEX people_inbox ON people_requests(recipient_id);
CREATE INDEX people_outbox ON people_requests(sender_id);
