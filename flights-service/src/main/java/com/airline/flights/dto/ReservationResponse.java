package com.airline.flights.dto;

import java.math.BigDecimal;
import java.util.List;

public record ReservationResponse(Long flightId, List<String> seatNumbers, BigDecimal totalFare) {
}
