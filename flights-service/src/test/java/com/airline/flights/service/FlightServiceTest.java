package com.airline.flights.service;

import com.airline.flights.dto.FlightRequest;
import com.airline.flights.dto.FlightResponse;
import com.airline.flights.dto.ReservationResponse;
import com.airline.flights.entity.Airplane;
import com.airline.flights.entity.Airport;
import com.airline.flights.entity.City;
import com.airline.flights.entity.Flight;
import com.airline.flights.exception.BadRequestException;
import com.airline.flights.exception.InsufficientSeatsException;
import com.airline.flights.exception.ResourceNotFoundException;
import com.airline.flights.repository.AirplaneRepository;
import com.airline.flights.repository.AirportRepository;
import com.airline.flights.repository.FlightRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FlightServiceTest {

    @Mock
    private FlightRepository flightRepository;
    @Mock
    private AirplaneRepository airplaneRepository;
    @Mock
    private AirportRepository airportRepository;
    @Mock
    private com.airline.flights.repository.FlightSeatRepository flightSeatRepository;
    @InjectMocks
    private FlightService flightService;

    private static final Instant DEPARTURE = Instant.parse("2026-11-01T09:00:00Z");
    private static final Instant ARRIVAL = Instant.parse("2026-11-01T11:30:00Z");

    private FlightRequest request(Instant dep, Instant arr, Long fromAirport, Long toAirport) {
        return new FlightRequest("ai-101", 1L, fromAirport, toAirport, dep, arr, new BigDecimal("5200.00"), "A12");
    }

    private Airport airport(long id, String name, String cityName) {
        City city = new City(cityName);
        city.setId(id);
        Airport airport = new Airport();
        airport.setId(id);
        airport.setName(name);
        airport.setCity(city);
        return airport;
    }

    @Test
    void createRejectsArrivalNotAfterDeparture() {
        assertThrows(BadRequestException.class,
                () -> flightService.create(request(ARRIVAL, DEPARTURE, 10L, 20L)));
        assertThrows(BadRequestException.class,
                () -> flightService.create(request(DEPARTURE, DEPARTURE, 10L, 20L)));
    }

    @Test
    void createRejectsSameDepartureAndArrivalAirport() {
        assertThrows(BadRequestException.class,
                () -> flightService.create(request(DEPARTURE, ARRIVAL, 10L, 10L)));
    }

    @Test
    void createTakesSeatsFromAirplaneCapacityAndNormalisesFlightNumber() {
        Airplane airplane = new Airplane();
        airplane.setId(1L);
        airplane.setModelNumber("Boeing 737");
        airplane.setCapacity(300);

        when(flightRepository.existsByFlightNumberIgnoreCase("AI-101")).thenReturn(false);
        when(airplaneRepository.findById(1L)).thenReturn(Optional.of(airplane));
        when(airportRepository.findById(10L)).thenReturn(Optional.of(airport(10L, "Kempegowda International Airport", "Bengaluru")));
        when(airportRepository.findById(20L)).thenReturn(Optional.of(airport(20L, "Indira Gandhi International Airport", "Delhi")));
        when(flightRepository.save(any(Flight.class))).thenAnswer(invocation -> invocation.getArgument(0));

        FlightResponse response = flightService.create(request(DEPARTURE, ARRIVAL, 10L, 20L));

        ArgumentCaptor<Flight> saved = ArgumentCaptor.forClass(Flight.class);
        verify(flightRepository).save(saved.capture());
        assertEquals("AI-101", saved.getValue().getFlightNumber());
        assertEquals(300, saved.getValue().getTotalSeats());
        assertEquals(300, saved.getValue().getAvailableSeats());
        assertEquals(300, response.availableSeats());
        assertEquals("Bengaluru", response.departureAirport().cityName());
    }

    private Flight storedFlight(int available) {
        Airplane airplane = new Airplane();
        airplane.setModelNumber("Boeing 737");
        Flight flight = new Flight();
        flight.setId(1L);
        flight.setFlightNumber("AI-101");
        flight.setAirplane(airplane);
        flight.setPrice(new BigDecimal("1000.00"));
        flight.setTotalSeats(180);
        flight.setAvailableSeats(available);
        return flight;
    }

    @Test
    void reserveSeatsChargesByCabinAndRecordsEachSeat() {
        when(flightRepository.reserveSeats(1L, 2)).thenReturn(1);
        when(flightRepository.findWithDetailsById(1L)).thenReturn(Optional.of(storedFlight(178)));

        ReservationResponse response = flightService.reserveSeats(1L, List.of("1a", "20C"), "booking-7");

        assertEquals(new BigDecimal("3500.00"), response.totalFare());
        verify(flightSeatRepository).take(1L, "1A", "booking-7");
        verify(flightSeatRepository).take(1L, "20C", "booking-7");
    }

    @Test
    void reserveSeatsFailsWithConflictWhenNotEnoughSeatsLeft() {
        when(flightRepository.reserveSeats(1L, 2)).thenReturn(0);
        when(flightRepository.findWithDetailsById(1L)).thenReturn(Optional.of(storedFlight(1)));

        InsufficientSeatsException ex = assertThrows(InsufficientSeatsException.class,
                () -> flightService.reserveSeats(1L, List.of("20A", "20B"), "booking-7"));
        assertEquals("Only 1 seat(s) left on flight AI-101, requested 2", ex.getMessage());
    }

    @Test
    void reserveSeatsRejectsDuplicatesAndUnknownSeats() {
        assertThrows(BadRequestException.class,
                () -> flightService.reserveSeats(1L, List.of("20A", "20a"), "booking-7"));

        when(flightRepository.reserveSeats(1L, 1)).thenReturn(1);
        when(flightRepository.findWithDetailsById(1L)).thenReturn(Optional.of(storedFlight(179)));
        assertThrows(BadRequestException.class,
                () -> flightService.reserveSeats(1L, List.of("99Z"), "booking-7"));
    }

    @Test
    void reserveSeatsFailsWithNotFoundForUnknownFlight() {
        when(flightRepository.reserveSeats(99L, 1)).thenReturn(0);
        when(flightRepository.findWithDetailsById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> flightService.reserveSeats(99L, List.of("1A"), "booking-7"));
    }

    @Test
    void releaseAddsBackOnlyTheSeatsActuallyRemoved() {
        Flight flight = storedFlight(178);
        flight.setDepartureAirport(airport(10L, "Kempegowda", "Bengaluru"));
        flight.setArrivalAirport(airport(20L, "Indira Gandhi", "Delhi"));
        when(flightRepository.lockById(1L)).thenReturn(Optional.of(flight));
        when(flightRepository.findWithDetailsById(1L)).thenReturn(Optional.of(flight));
        when(flightSeatRepository.release(1L, "booking-7", List.of("20A", "20B"))).thenReturn(1);
        when(flightRepository.releaseSeats(1L, 1)).thenReturn(1);

        flightService.releaseSeats(1L, List.of("20A", "20B"), "booking-7");

        verify(flightRepository).releaseSeats(1L, 1);
    }
}
