package com.airline.booking.client;

import com.airline.booking.dto.ApiResult;
import com.airline.booking.exception.ServiceUnavailableException;
import feign.FeignException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Supplier;

/**
 * Thin wrapper over {@link FlightsClient}: unwraps the {success,data} envelope and turns connection problems
 * (timeout, refused, no instance registered) into a 503.
 * HTTP error statuses are already mapped to proper exceptions by {@link FlightsErrorDecoder}.
 */
@Component
public class FlightsGateway {

    private final FlightsClient client;

    public FlightsGateway(FlightsClient client) {
        this.client = client;
    }

    public FlightDto getFlight(Long id) {
        return unwrap(() -> client.getFlight(id));
    }

    public ReservationDto reserveSeats(Long id, List<String> seatNumbers, String bookingRef) {
        return unwrap(() -> client.reserveSeats(id, new SeatRequest(seatNumbers, bookingRef)));
    }

    public FlightDto releaseSeats(Long id, List<String> seatNumbers, String bookingRef) {
        return unwrap(() -> client.releaseSeats(id, new SeatRequest(seatNumbers, bookingRef)));
    }

    private <T> T unwrap(Supplier<ApiResult<T>> call) {
        try {
            ApiResult<T> result = call.get();
            if (result == null || result.data() == null) {
                throw new ServiceUnavailableException("The flights service returned an empty response");
            }
            return result.data();
        } catch (FeignException e) {
            throw new ServiceUnavailableException("The flights service could not be reached, please try again");
        }
    }
}
