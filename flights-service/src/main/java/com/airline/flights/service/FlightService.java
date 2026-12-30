package com.airline.flights.service;

import com.airline.flights.config.CacheNames;
import com.airline.flights.dto.FlightRequest;
import com.airline.flights.dto.FlightResponse;
import com.airline.flights.dto.FlightSearchCriteria;
import com.airline.flights.dto.FlightUpdateRequest;
import com.airline.flights.dto.ReservationResponse;
import com.airline.flights.dto.SeatMapResponse;
import com.airline.flights.entity.FlightSeat;
import com.airline.flights.repository.FlightSeatRepository;
import com.airline.flights.seat.SeatLayout;
import com.airline.flights.entity.Airplane;
import com.airline.flights.entity.Airport;
import com.airline.flights.entity.Flight;
import com.airline.flights.exception.BadRequestException;
import com.airline.flights.exception.DuplicateResourceException;
import com.airline.flights.exception.InsufficientSeatsException;
import com.airline.flights.exception.ResourceNotFoundException;
import com.airline.flights.mapper.Mappers;
import com.airline.flights.repository.AirplaneRepository;
import com.airline.flights.repository.AirportRepository;
import com.airline.flights.repository.FlightRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FlightService {

    private final FlightRepository flightRepository;
    private final AirplaneRepository airplaneRepository;
    private final AirportRepository airportRepository;
    private final FlightSeatRepository flightSeatRepository;

    @Transactional
    @CacheEvict(cacheNames = CacheNames.FLIGHTS, allEntries = true)
    public FlightResponse create(FlightRequest request) {
        validateTimes(request.departureTime(), request.arrivalTime());
        if (request.departureAirportId().equals(request.arrivalAirportId())) {
            throw new BadRequestException("Departure and arrival airport must be different");
        }
        String flightNumber = request.flightNumber().trim().toUpperCase();
        if (flightRepository.existsByFlightNumberIgnoreCase(flightNumber)) {
            throw new DuplicateResourceException("Flight number already exists: " + flightNumber);
        }

        Airplane airplane = airplaneRepository.findById(request.airplaneId())
                .orElseThrow(() -> new ResourceNotFoundException("Airplane not found with id " + request.airplaneId()));
        Airport departure = findAirport(request.departureAirportId());
        Airport arrival = findAirport(request.arrivalAirportId());

        Flight flight = new Flight();
        flight.setFlightNumber(flightNumber);
        flight.setAirplane(airplane);
        flight.setDepartureAirport(departure);
        flight.setArrivalAirport(arrival);
        flight.setDepartureTime(request.departureTime());
        flight.setArrivalTime(request.arrivalTime());
        flight.setPrice(request.price());
        flight.setBoardingGate(request.boardingGate());
        flight.setTotalSeats(airplane.getCapacity());
        flight.setAvailableSeats(airplane.getCapacity());
        return Mappers.toFlightResponse(flightRepository.save(flight));
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheNames.FLIGHT, key = "#id")
    public FlightResponse get(Long id) {
        return Mappers.toFlightResponse(findWithDetails(id));
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheNames.FLIGHTS, key = "#criteria.toString()")
    public List<FlightResponse> search(FlightSearchCriteria criteria) {
        Sort sort = Sort.by(Sort.Direction.fromString(criteria.order()), criteria.sortBy()).and(Sort.by("id"));
        Page<Flight> page = flightRepository.findAll(toSpecification(criteria),
                PageRequest.of(criteria.page(), criteria.size(), sort));
        return Mappers.mapAll(page.getContent(), Mappers::toFlightResponse);
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = CacheNames.FLIGHT, key = "#id"),
            @CacheEvict(cacheNames = CacheNames.FLIGHTS, allEntries = true)
    })
    public FlightResponse update(Long id, FlightUpdateRequest request) {
        Flight flight = findWithDetails(id);
        Instant departure = request.departureTime() != null ? request.departureTime() : flight.getDepartureTime();
        Instant arrival = request.arrivalTime() != null ? request.arrivalTime() : flight.getArrivalTime();
        validateTimes(departure, arrival);

        flight.setDepartureTime(departure);
        flight.setArrivalTime(arrival);
        if (request.price() != null) {
            flight.setPrice(request.price());
        }
        if (request.boardingGate() != null) {
            flight.setBoardingGate(request.boardingGate());
        }
        return Mappers.toFlightResponse(flight);
    }

    @Transactional(readOnly = true)
    public SeatMapResponse seatMap(Long id) {
        Flight flight = findWithDetails(id);
        Set<String> taken = flightSeatRepository.findByFlightId(id).stream()
                .map(FlightSeat::getSeatNumber).collect(Collectors.toSet());
        List<SeatMapResponse.SeatView> seats = layoutOf(flight).seats().stream()
                .map(s -> new SeatMapResponse.SeatView(s.number(), s.row(), s.column(), s.cabin().name(),
                        s.position().name(), s.aisleAfter(), s.extraLegroom(), !taken.contains(s.number()),
                        SeatLayout.fare(flight.getPrice(), s.cabin())))
                .toList();
        return new SeatMapResponse(flight.getId(), flight.getFlightNumber(), flight.getAirplane().getModelNumber(), seats);
    }

    /**
     * Atomically takes the named seats: all of them or none. Used by the booking service.
     * The counter UPDATE runs first: it locks the flight row, so reservations for one flight are serialised and the
     * reads that follow see every seat committed before us.
     * @throws InsufficientSeatsException (409) if any seat is already taken
     */
    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = CacheNames.FLIGHT, key = "#id"),
            @CacheEvict(cacheNames = CacheNames.FLIGHTS, allEntries = true)
    })
    public ReservationResponse reserveSeats(Long id, List<String> requested, String bookingRef) {
        List<String> seatNumbers = normalise(requested);
        int updated = flightRepository.reserveSeats(id, seatNumbers.size());
        Flight flight = findWithDetails(id);
        if (updated == 0) {
            throw new InsufficientSeatsException("Only " + flight.getAvailableSeats()
                    + " seat(s) left on flight " + flight.getFlightNumber() + ", requested " + seatNumbers.size());
        }

        // any exception below rolls the counter back
        SeatLayout layout = layoutOf(flight);
        BigDecimal total = BigDecimal.ZERO;
        for (String number : seatNumbers) {
            SeatLayout.Seat seat = layout.find(number);
            if (seat == null) {
                throw new BadRequestException("Seat " + number + " does not exist on flight " + flight.getFlightNumber());
            }
            total = total.add(SeatLayout.fare(flight.getPrice(), seat.cabin()));
        }
        List<String> taken = flightSeatRepository.findByFlightIdAndSeatNumberIn(id, seatNumbers).stream()
                .map(FlightSeat::getSeatNumber).sorted().toList();
        if (!taken.isEmpty()) {
            throw new InsufficientSeatsException("Seat(s) already taken: " + String.join(", ", taken));
        }
        seatNumbers.forEach(number -> flightSeatRepository.take(id, number, bookingRef));
        return new ReservationResponse(id, seatNumbers, total);
    }

    /** Gives back the seats held by bookingRef. Safe to repeat: seats not held by it are ignored. */
    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = CacheNames.FLIGHT, key = "#id"),
            @CacheEvict(cacheNames = CacheNames.FLIGHTS, allEntries = true)
    })
    public FlightResponse releaseSeats(Long id, List<String> requested, String bookingRef) {
        // same lock order as reserveSeats (flight row first) to avoid deadlocks
        flightRepository.lockById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Flight not found with id " + id));
        int removed = flightSeatRepository.release(id, bookingRef, normalise(requested));
        if (removed > 0 && flightRepository.releaseSeats(id, removed) == 0) {
            throw new BadRequestException("Cannot release " + removed + " seat(s): it would exceed the flight's capacity");
        }
        return Mappers.toFlightResponse(findWithDetails(id));
    }

    // ------------------------------------------------------------------ helpers

    private Flight findWithDetails(Long id) {
        return flightRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Flight not found with id " + id));
    }

    private Airport findAirport(Long id) {
        return airportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Airport not found with id " + id));
    }

    private static SeatLayout layoutOf(Flight flight) {
        return SeatLayout.forAircraft(flight.getAirplane().getModelNumber(), flight.getTotalSeats());
    }

    private static List<String> normalise(List<String> seatNumbers) {
        List<String> result = seatNumbers.stream().map(s -> s.trim().toUpperCase(Locale.ROOT)).toList();
        if (new HashSet<>(result).size() != result.size()) {
            throw new BadRequestException("The same seat was requested twice");
        }
        return result;
    }

    private static void validateTimes(Instant departure, Instant arrival) {
        if (!arrival.isAfter(departure)) {
            throw new BadRequestException("Arrival time must be after departure time");
        }
    }

    private static Specification<Flight> toSpecification(FlightSearchCriteria c) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (c.departureAirportId() != null) {
                predicates.add(cb.equal(root.get("departureAirport").get("id"), c.departureAirportId()));
            }
            if (c.arrivalAirportId() != null) {
                predicates.add(cb.equal(root.get("arrivalAirport").get("id"), c.arrivalAirportId()));
            }
            if (c.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("price"), c.minPrice()));
            }
            if (c.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("price"), c.maxPrice()));
            }
            if (c.departureDate() != null) {
                Instant start = c.departureDate().atStartOfDay(ZoneOffset.UTC).toInstant();
                Instant end = start.plus(1, ChronoUnit.DAYS);
                predicates.add(cb.greaterThanOrEqualTo(root.<Instant>get("departureTime"), start));
                predicates.add(cb.lessThan(root.<Instant>get("departureTime"), end));
            }
            if (c.seats() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<Integer>get("availableSeats"), c.seats()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
