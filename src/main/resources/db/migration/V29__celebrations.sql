-- Celebrations: birthdays and top performers, with wishes and small virtual gifts from teammates.

-- Optional; only the month and day are used for the birthday popup (the year is never shown).
ALTER TABLE users ADD COLUMN date_of_birth date;

CREATE TABLE celebration_wishes (
    id            uuid PRIMARY KEY,
    occasion      varchar(20)  NOT NULL,
    -- Which celebration: "BIRTHDAY-2026" or "AWARD-<award id>".
    occasion_key  varchar(64)  NOT NULL,
    recipient_id  uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    sender_id     uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    gift          varchar(20)  NOT NULL,
    message       varchar(300),
    created_at    timestamptz  NOT NULL,
    CONSTRAINT celebration_wishes_occasion_check CHECK (occasion IN ('BIRTHDAY', 'TOP_PERFORMER')),
    CONSTRAINT celebration_wishes_gift_check
        CHECK (gift IN ('CAKE', 'FLOWERS', 'COFFEE', 'BALLOON', 'TROPHY', 'HEART', 'CLAP', 'STAR')),
    -- One wish per person per celebration.
    CONSTRAINT uq_celebration_wishes_sender UNIQUE (occasion_key, recipient_id, sender_id)
);

CREATE INDEX idx_celebration_wishes_occasion ON celebration_wishes (occasion_key, recipient_id, created_at DESC);

ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check CHECK (type IN (
    'TASK_ASSIGNED', 'TASK_UPDATED', 'TASK_COMPLETED', 'TASK_OVERDUE', 'TASK_COMMENTED', 'TASK_REMINDER',
    'APPROVAL_REQUEST', 'APPROVAL_APPROVED', 'APPROVAL_REJECTED',
    'USER_MENTIONED',
    'SYSTEM_ANNOUNCEMENT', 'SYSTEM_MAINTENANCE',
    'MEETING_INVITED', 'MEETING_UPDATED', 'MEETING_CANCELLED',
    'PERFORMANCE_AWARD',
    'CELEBRATION_WISH'
));
