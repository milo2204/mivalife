-- The admin page's "Registered students": delete a student's registration (one class, or a whole 4-class
-- bundle) or the student with all their registrations. Only ADMIN gets it.
INSERT INTO permission (code, description) VALUES
    ('registrations.delete', 'Delete students'' registrations, or a student with all their registrations');

INSERT INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM role r JOIN permission p ON r.name = 'ADMIN' AND p.code = 'registrations.delete';
