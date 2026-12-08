-- One morning notification per birthday: a row per person per year, so a re-run or a restart never
-- announces the same birthday twice.
CREATE TABLE celebration_birthday_announcements (
    id             uuid PRIMARY KEY,
    user_id        uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    birthday_year  integer     NOT NULL,
    announced_at   timestamptz NOT NULL,
    CONSTRAINT uq_birthday_announcement UNIQUE (user_id, birthday_year)
);

ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check CHECK (type IN (
    'TASK_ASSIGNED', 'TASK_UPDATED', 'TASK_COMPLETED', 'TASK_OVERDUE', 'TASK_COMMENTED', 'TASK_REMINDER',
    'APPROVAL_REQUEST', 'APPROVAL_APPROVED', 'APPROVAL_REJECTED',
    'USER_MENTIONED',
    'SYSTEM_ANNOUNCEMENT', 'SYSTEM_MAINTENANCE',
    'MEETING_INVITED', 'MEETING_UPDATED', 'MEETING_CANCELLED',
    'PERFORMANCE_AWARD',
    'CELEBRATION_WISH',
    'CELEBRATION_BIRTHDAY'
));
