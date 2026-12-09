-- "Wishes I received": every wish to one person, newest first.
CREATE INDEX idx_celebration_wishes_recipient ON celebration_wishes (recipient_id, created_at DESC);
