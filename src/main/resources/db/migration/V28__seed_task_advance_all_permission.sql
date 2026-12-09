-- Moving a task to IN_PROGRESS / IN_REVIEW / BLOCKED was assignee-only
-- (tasks:transition:advance:own), with no override even for ADMIN.
-- tasks:transition:advance:all lifts the assignee check.

INSERT INTO permissions (id, name, module, action, is_active, description, created_at, updated_at)
VALUES
    (gen_random_uuid(), 'tasks:transition:advance:all', 'TASK', 'transition-advance-all', true,
        'Advance any task through the workflow (To Do, In Progress, In Review, Blocked), even when not the assignee',
        now(), now())
ON CONFLICT (name) DO NOTHING;

-- ADMIN holds every permission (V7); grant the new one too.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.name = 'tasks:transition:advance:all'
WHERE r.name = 'ADMIN'
ON CONFLICT DO NOTHING;
