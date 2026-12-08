-- Submitted work goes to the task's creator for review. The creator may name one other person to
-- review it instead of / as well as them (e.g. while away). Null: only the creator reviews.
ALTER TABLE tasks ADD COLUMN reviewer_id uuid REFERENCES users (id) ON DELETE SET NULL;
CREATE INDEX IF NOT EXISTS idx_tasks_reviewer ON tasks (reviewer_id) WHERE reviewer_id IS NOT NULL;
