-- =====================================================================
-- MIVA LIFE: announcements, the carousel above the Classes section on the home page.
-- Managed on the admin page (/admin.html#announcements) by users with announcements.manage.
-- =====================================================================

CREATE TABLE announcement (
    id               BIGSERIAL     PRIMARY KEY,
    title            VARCHAR(120)  NOT NULL,
    body             VARCHAR(600),
    -- Spanish text for the website's Spanish page; NULL = the English text is shown
    title_es         VARCHAR(120),
    body_es          VARCHAR(600),
    -- Optional button: both label and URL, or neither. URL is relative ("/#classes") or http(s)://
    link_label       VARCHAR(40),
    link_label_es    VARCHAR(40),
    link_url         VARCHAR(500),
    -- Shown from starts_on to ends_on, both included, in studio time; NULL = no limit
    starts_on        DATE,
    ends_on          DATE,
    active           BOOLEAN       NOT NULL DEFAULT TRUE,     -- false = hidden, kept for later
    sort_order       INTEGER       NOT NULL DEFAULT 0,        -- order in the carousel, lowest first
    -- When the slide's image (announcement_image) was last uploaded; NULL = no image. Part of its address.
    image_updated_at TIMESTAMP WITH TIME ZONE,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT announcement_dates CHECK (starts_on IS NULL OR ends_on IS NULL OR ends_on >= starts_on),
    CONSTRAINT announcement_link CHECK ((link_label IS NULL) = (link_url IS NULL))
);

-- The slide's image, in its own table so the list never loads it (like class_image)
CREATE TABLE announcement_image (
    announcement_id  BIGINT       PRIMARY KEY REFERENCES announcement (id) ON DELETE CASCADE,
    content_type     VARCHAR(30)  NOT NULL,                   -- image/jpeg, image/png or image/webp
    data             BYTEA        NOT NULL
);

INSERT INTO permission (code, description) VALUES
    ('announcements.manage', 'Announcements: add, edit, order and remove the home page''s announcement slides');

INSERT INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM role r JOIN permission p ON r.name = 'ADMIN' AND p.code = 'announcements.manage';
