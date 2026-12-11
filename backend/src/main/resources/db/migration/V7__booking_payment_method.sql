-- =====================================================================
-- MIVA LIFE: how the student chose to pay for a booking.
-- =====================================================================

-- Chosen on the website's payment page: IN_PERSON (at the studio) or ZELLE.
-- NULL = booked before this migration, or there was nothing to pay (only free first classes).
ALTER TABLE booking
    ADD COLUMN payment_method VARCHAR(20) CHECK (payment_method IN ('IN_PERSON', 'ZELLE'));
