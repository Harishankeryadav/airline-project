package com.airline.flights.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/** A taken seat. Free seats have no row. The primary key makes selling a seat twice impossible. */
@Entity
@Table(name = "flight_seats")
@IdClass(FlightSeat.Key.class)
@Getter
@NoArgsConstructor
public class FlightSeat {

    @Id
    @Column(name = "flight_id")
    private Long flightId;

    @Id
    @Column(name = "seat_number", length = 5)
    private String seatNumber;

    @Column(name = "booking_ref", nullable = false, length = 64)
    private String bookingRef;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private Long flightId;
        private String seatNumber;
    }
}
