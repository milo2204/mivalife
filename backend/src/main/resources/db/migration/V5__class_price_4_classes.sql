-- =====================================================================
-- MIVA LIFE: what 4 classes of a class cost together, set on the admin page.
-- =====================================================================

-- Cost of 4 classes in US dollars, e.g. 64.00. NULL = not set yet (classes that existed before
-- this migration); the admin page asks for it when adding a class and when editing one.
ALTER TABLE dance_class
    ADD COLUMN price_4_classes NUMERIC(8, 2) CHECK (price_4_classes >= 0);
