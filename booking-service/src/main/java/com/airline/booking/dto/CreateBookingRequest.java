package com.airline.booking.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Note: no userId - the booking always belongs to the signed-in user from the token. */
public record CreateBookingRequest(
        @NotNull(message = "flightId is required")
        Long flightId,

        @NotEmpty(message = "seatNumbers is required")
        @Size(max = 9, message = "You can book at most 9 seats at once")
        List<@Pattern(regexp = "[1-9][0-9]{0,2}[A-HJ-K]", message = "not a seat number") String> seatNumbers) {
}
