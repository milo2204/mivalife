-- =====================================================================
-- MIVA LIFE: what one class costs, set on the admin page.
-- =====================================================================

-- Price of one class in US dollars, e.g. 18.00. NULL = not set yet (classes that existed before
-- this migration); the admin page asks for it when adding a class and when editing one.
ALTER TABLE dance_class
    ADD COLUMN price NUMERIC(8, 2) CHECK (price >= 0);
