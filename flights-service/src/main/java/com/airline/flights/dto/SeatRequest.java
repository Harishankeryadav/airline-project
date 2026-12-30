package com.airline.flights.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** bookingRef identifies the owner of the seats, so a release can never free someone else's seat. */
public record SeatRequest(
        @NotEmpty(message = "seatNumbers is required")
        @Size(max = 9, message = "at most 9 seats at once")
        List<@NotBlank String> seatNumbers,

        @NotBlank(message = "bookingRef is required")
        @Size(max = 64)
        String bookingRef) {
}
