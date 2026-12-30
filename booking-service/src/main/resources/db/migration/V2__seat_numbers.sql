-- Bookings made before seat selection have no seat numbers: start from a fresh database.
ALTER TABLE bookings ADD COLUMN seat_numbers VARCHAR(60) NOT NULL;
