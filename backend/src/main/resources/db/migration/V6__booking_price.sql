-- =====================================================================
-- MIVA LIFE: the price each booking was made at.
-- =====================================================================

-- What this date costs the student, in US dollars, worked out when it was booked:
-- 0 for the free first class of a class, dance_class.price_4_classes when the registration booked
-- 4 or more dates of the class, otherwise dance_class.price. Kept here so later price changes don't
-- change past bookings. NULL = booked before this migration, or the class had no price set.
ALTER TABLE booking
    ADD COLUMN price NUMERIC(8, 2) CHECK (price >= 0);
