package com.airline.flights.repository;

import com.airline.flights.entity.FlightSeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface FlightSeatRepository extends JpaRepository<FlightSeat, FlightSeat.Key> {

    List<FlightSeat> findByFlightId(Long flightId);

    List<FlightSeat> findByFlightIdAndSeatNumberIn(Long flightId, Collection<String> seatNumbers);

    /** Native insert: save() would silently overwrite an existing row with the same key. */
    @Modifying
    @Query(value = "insert into flight_seats (flight_id, seat_number, booking_ref, created_at) "
            + "values (:flightId, :seatNumber, :bookingRef, UTC_TIMESTAMP(6))", nativeQuery = true)
    void take(@Param("flightId") Long flightId, @Param("seatNumber") String seatNumber,
              @Param("bookingRef") String bookingRef);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from FlightSeat s where s.flightId = :flightId and s.bookingRef = :bookingRef "
            + "and s.seatNumber in :seatNumbers")
    int release(@Param("flightId") Long flightId, @Param("bookingRef") String bookingRef,
                @Param("seatNumbers") Collection<String> seatNumbers);
}
