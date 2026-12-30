package com.airline.flights.dto;

import java.math.BigDecimal;
import java.util.List;

public record SeatMapResponse(Long flightId, String flightNumber, String airplaneModel, List<SeatView> seats) {

    public record SeatView(String seatNumber, int row, String column, String cabin, String position,
                           boolean aisleAfter, boolean extraLegroom, boolean available, BigDecimal price) {
    }
}
