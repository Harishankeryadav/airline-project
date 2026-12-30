package com.airline.booking.client;

import java.util.List;

public record SeatRequest(List<String> seatNumbers, String bookingRef) {
}
