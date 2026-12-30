package com.airline.booking.client;

import java.math.BigDecimal;
import java.util.List;

/** flights-service's answer to a seat reservation; totalFare depends on the cabin of each seat. */
public record ReservationDto(Long flightId, List<String> seatNumbers, BigDecimal totalFare) {
}
