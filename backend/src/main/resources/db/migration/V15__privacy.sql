-- GDPR (see the privacy policy, frontend/src/privacy/PrivacyPage.tsx).
--
-- Consent: when a student (registration) or a contact-form sender ticked "I have read the privacy
-- policy", and which version of the policy it was (com.miva.privacy.PrivacyPolicy.VERSION).
ALTER TABLE student
    ADD COLUMN privacy_accepted_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN privacy_version     VARCHAR(20),
    -- Set when an admin erased the student (admin page, Privacy): name, email and phone were replaced,
    -- the other personal fields emptied; the bookings stay, with their amounts, for the accounts.
    ADD COLUMN erased_at           TIMESTAMP WITH TIME ZONE;

ALTER TABLE inquiry
    ADD COLUMN privacy_accepted_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN privacy_version     VARCHAR(20);

-- The admin page's Privacy page: download everything stored about a person, or erase them. Only ADMIN.
INSERT INTO permission (code, description) VALUES
    ('privacy.manage', 'Privacy requests: download or erase everything stored about a person');

INSERT INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM role r JOIN permission p ON r.name = 'ADMIN' AND p.code = 'privacy.manage';
