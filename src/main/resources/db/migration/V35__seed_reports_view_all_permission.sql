-- Reports and performance rankings can be filtered by department and position. Callers holding
-- reports:view:all (and the ADMIN role, always) may use any department or position; everyone else is
-- limited to their own department and the ones they manage. Grant it to any role that needs the full
-- view, e.g. HR or a reporting role.
INSERT INTO permissions (id, name, module, action, is_active, description, created_at, updated_at)
VALUES
    (gen_random_uuid(), 'reports:view:all', 'REPORT', 'view-all', true,
        'View the dashboard, reports and performance rankings for every department and position',
        now(), now())
ON CONFLICT (name) DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.name = 'reports:view:all'
WHERE r.name = 'ADMIN'
ON CONFLICT DO NOTHING;
