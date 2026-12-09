-- Approval no longer depends on a review scope: submitted work is reviewed by the task's creator, the
-- reviewer they named, or (once neither account is active) the department manager (see V33 and
-- Task#reportsTo). These grants no longer decide anything, so remove them rather than leave roles that
-- appear to control approval.
DELETE FROM role_permissions
WHERE permission_id IN (
    SELECT id FROM permissions
    WHERE name IN ('tasks:transition:review:all',
                   'tasks:transition:review:department',
                   'tasks:transition:review:team'));

DELETE FROM permissions
WHERE name IN ('tasks:transition:review:all',
               'tasks:transition:review:department',
               'tasks:transition:review:team');
