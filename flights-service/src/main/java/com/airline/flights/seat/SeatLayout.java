package com.airline.flights.seat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Airline-style cabin derived from the aircraft model and capacity. Pure Java, no framework.
 * Narrow body: economy ABC-DEF, business AC-DF. Wide body: economy ABC-DEFG-HJK, business AC-DG-HK.
 * As on real aircraft there is no letter I. The seat count always equals the capacity.
 */
public final class SeatLayout {

    public enum Cabin { BUSINESS, ECONOMY }

    public enum Position { WINDOW, MIDDLE, AISLE }

    public record Seat(String number, int row, String column, Cabin cabin, Position position,
                       boolean aisleAfter, boolean extraLegroom) {
    }

    private static final BigDecimal BUSINESS_MULTIPLIER = new BigDecimal("2.5");

    private final Map<String, Seat> seats = new LinkedHashMap<>();

    private SeatLayout() {
    }

    public static SeatLayout forAircraft(String model, int capacity) {
        String name = model == null ? "" : model.toUpperCase(Locale.ROOT);
        boolean narrow = name.contains("737") || name.contains("A320") || name.contains("A321") || capacity <= 250;
        List<String> economy = narrow ? List.of("ABC", "DEF") : List.of("ABC", "DEFG", "HJK");
        List<String> business = narrow ? List.of("AC", "DF") : List.of("AC", "DG", "HK");
        int perBusinessRow = String.join("", business).length();
        // about 10% of the aircraft is business class; very small aircraft are all economy
        int businessRows = capacity < 30 ? 0 : Math.max(1, capacity / 10 / perBusinessRow);

        SeatLayout layout = new SeatLayout();
        int row = 1;
        for (; row <= businessRows; row++) {
            layout.addRow(row, business, Cabin.BUSINESS, false, capacity);
        }
        int firstEconomyRow = row;
        for (; layout.seats.size() < capacity; row++) {
            layout.addRow(row, economy, Cabin.ECONOMY, row == firstEconomyRow, capacity);
        }
        return layout;
    }

    private void addRow(int row, List<String> blocks, Cabin cabin, boolean extraLegroom, int capacity) {
        for (int b = 0; b < blocks.size(); b++) {
            String block = blocks.get(b);
            for (int i = 0; i < block.length() && seats.size() < capacity; i++) {
                boolean window = (b == 0 && i == 0) || (b == blocks.size() - 1 && i == block.length() - 1);
                boolean aisle = (i == 0 && b > 0) || (i == block.length() - 1 && b < blocks.size() - 1);
                Position position = window ? Position.WINDOW : aisle ? Position.AISLE : Position.MIDDLE;
                String column = String.valueOf(block.charAt(i));
                boolean aisleAfter = i == block.length() - 1 && b < blocks.size() - 1;
                seats.put(row + column, new Seat(row + column, row, column, cabin, position, aisleAfter, extraLegroom));
            }
        }
    }

    public List<Seat> seats() {
        return new ArrayList<>(seats.values());
    }

    /** @return the seat, or null if this aircraft has no such seat */
    public Seat find(String number) {
        return seats.get(number);
    }

    public static BigDecimal fare(BigDecimal economyFare, Cabin cabin) {
        BigDecimal fare = cabin == Cabin.BUSINESS ? economyFare.multiply(BUSINESS_MULTIPLIER) : economyFare;
        return fare.setScale(2, RoundingMode.HALF_UP);
    }
}
