-- Numbered 101 so it also applies cleanly to dev databases that already ran db/dev/V100.
CREATE TABLE flight_seats (
    flight_id    BIGINT      NOT NULL,
    seat_number  VARCHAR(5)  NOT NULL,
    booking_ref  VARCHAR(64) NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (flight_id, seat_number),
    CONSTRAINT fk_flight_seats_flight FOREIGN KEY (flight_id) REFERENCES flights (id) ON DELETE CASCADE,
    INDEX idx_flight_seats_booking (flight_id, booking_ref)
) ENGINE = InnoDB;
