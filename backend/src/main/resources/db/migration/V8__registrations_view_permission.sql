-- The admin page's "Registered students" list: who registered, for which classes, and how they pay.
-- Only ADMIN gets it (instructors and students don't inherit it: inheritance goes from ADMIN down).
INSERT INTO permission (code, description) VALUES
    ('registrations.view', 'See every registered student, their classes and how they pay');

INSERT INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM role r JOIN permission p ON r.name = 'ADMIN' AND p.code = 'registrations.view';
