-- =====================================================================
-- MIVA LIFE: which 4-class bundle a booking was bought in.
-- =====================================================================

-- The 4 bookings of one bundle (same class, same registration) share one id; NULL = not bought in a
-- bundle (regular price, free first class, or booked before this column existed). The admin page's
-- "Registered students" shows a bundle's classes on one line, with one Paid / Not paid for all of them.
ALTER TABLE booking
    ADD COLUMN bundle_id UUID;
