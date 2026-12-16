-- A photo for each class card on the website, uploaded on the admin page (Classes → Add photo).
-- The image itself is in its own table so the class list never loads it; dance_class.image_updated_at
-- says whether there is one (null = none) and is part of its address, so browsers fetch a new photo
-- as soon as it is changed. Deleting a class deletes its photo.
ALTER TABLE dance_class ADD COLUMN image_updated_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE class_image (
    dance_class_id  BIGINT       PRIMARY KEY REFERENCES dance_class (id) ON DELETE CASCADE,
    content_type    VARCHAR(30)  NOT NULL,                    -- image/jpeg, image/png or image/webp
    data            BYTEA        NOT NULL
);
