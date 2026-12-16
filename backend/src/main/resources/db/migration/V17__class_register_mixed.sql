-- Which register button a class card shows on the website, chosen on the admin page (Classes → Edit):
-- FALSE = "Register" (only this class's calendar), TRUE = "Register mixed classes" (one calendar with
-- every class, like the button at the top of the Classes section).
ALTER TABLE dance_class ADD COLUMN register_mixed BOOLEAN NOT NULL DEFAULT FALSE;
