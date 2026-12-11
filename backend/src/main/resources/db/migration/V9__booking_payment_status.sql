-- =====================================================================
-- MIVA LIFE: whether the studio verified a booking's payment.
-- =====================================================================

-- Set by an admin on the "Registered students" page (Paid / Not paid). Each change emails the student.
--   PENDING      not checked yet (every booking starts here)
--   VERIFIED     the studio confirmed the payment
--   NOT_VERIFIED the studio could not confirm it: the student was asked to pay
ALTER TABLE booking
    ADD COLUMN payment_status     VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (payment_status IN ('PENDING', 'VERIFIED', 'NOT_VERIFIED')),
    ADD COLUMN payment_checked_at TIMESTAMP WITH TIME ZONE,   -- when it was last marked
    ADD COLUMN payment_checked_by BIGINT REFERENCES users (id); -- who marked it

-- Only ADMIN marks payments (instructors and students don't inherit it: inheritance goes from ADMIN down).
INSERT INTO permission (code, description) VALUES
    ('payments.verify', 'Mark a student''s payment as paid or not paid, which emails them');

INSERT INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM role r JOIN permission p ON r.name = 'ADMIN' AND p.code = 'payments.verify';
