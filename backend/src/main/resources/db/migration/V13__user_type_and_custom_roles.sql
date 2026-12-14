-- The admin page's "Users" page: create, edit and remove sign-in accounts, give each a type and a role,
-- and create custom roles with their own permissions.

-- Who the person is (separate from the role, which decides what they may do):
--   STAFF       works at the studio (front desk, owner...); no student or instructor record
--   INSTRUCTOR  teaches; linked to an instructor record (instructor_id)
--   STUDENT     takes classes; linked to the student record with the same email (student_id)
ALTER TABLE users
    ADD COLUMN user_type VARCHAR(20) NOT NULL DEFAULT 'STAFF'
        CHECK (user_type IN ('STAFF', 'INSTRUCTOR', 'STUDENT'));

-- Existing accounts: from their links, else from their role
UPDATE users u SET user_type = 'INSTRUCTOR'
FROM role r
WHERE u.role_id = r.id AND (u.instructor_id IS NOT NULL OR r.name = 'INSTRUCTOR');

UPDATE users u SET user_type = 'STUDENT'
FROM role r
WHERE u.role_id = r.id AND u.instructor_id IS NULL AND (u.student_id IS NOT NULL OR r.name = 'STUDENT');

-- The three starting roles can't be renamed, changed or deleted on the admin page (so nobody can break
-- ADMIN by mistake); roles created there can.
ALTER TABLE role ADD COLUMN built_in BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE role SET built_in = TRUE WHERE name IN ('ADMIN', 'INSTRUCTOR', 'STUDENT');

-- Role names are unique whatever the letter case
CREATE UNIQUE INDEX uq_role_name_lower ON role (lower(name));

UPDATE permission
SET description = 'Add, edit and remove users, and create roles with their permissions'
WHERE code = 'users.manage';
