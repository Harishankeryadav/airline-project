import { useState } from "react";
import { bookingApi, flightsApi } from "../lib/endpoints.js";
import { formatPrice, sentenceCase } from "../lib/format.js";
import { useAction } from "../lib/useAction.js";
import { useAsync } from "../lib/useAsync.js";
import { ErrorNote, Spinner } from "./ui.jsx";

const MAX_SEATS_PER_BOOKING = 9;

function seatLabel(seat) {
  const extra = seat.extraLegroom ? ", extra legroom" : "";
  const taken = seat.available ? "" : ", taken";
  return `Seat ${seat.seatNumber}, ${seat.position.toLowerCase()}, ${sentenceCase(seat.cabin)}${extra}, ${formatPrice(seat.price)}${taken}`;
}

function toRows(seats) {
  const rows = new Map();
  for (const seat of seats) {
    if (!rows.has(seat.row)) rows.set(seat.row, []);
    rows.get(seat.row).push(seat);
  }
  return [...rows.entries()];
}

/** Pick exactly the requested number of seats and book them. */
export default function SeatMap({ flightId, passengers = 1, onBooked }) {
  const map = useAsync(() => flightsApi.getSeatMap(flightId), [flightId]);
  const [selected, setSelected] = useState([]);

  const requiredSeats = Math.max(1, Math.min(MAX_SEATS_PER_BOOKING, Number(passengers) || 1));

  const book = useAction(async () => {
    if (selected.length !== requiredSeats) {
      throw new Error(`Select exactly ${requiredSeats} seat(s) to continue.`);
    }
    try {
      const booking = await bookingApi.create({ flightId, seatNumbers: selected.map((s) => s.seatNumber) });
      onBooked(booking);
    } catch (e) {
      setSelected([]);
      map.reload();
      throw e;
    }
  });

  function toggle(seat) {
    setSelected((current) => {
      if (current.some((s) => s.seatNumber === seat.seatNumber)) {
        return current.filter((s) => s.seatNumber !== seat.seatNumber);
      }
      return current.length < requiredSeats ? [...current, seat] : current;
    });
  }

  const total = selected.reduce((sum, s) => sum + Number(s.price), 0);
  const chosen = new Set(selected.map((s) => s.seatNumber));

  return (
    <div className="seatmap">
      <ErrorNote message={book.error || map.error} />
      {!map.data && map.loading && <Spinner label="Loading seat map" />}
      {map.data && (
        <>
          <p className="sub">
            Select exactly {requiredSeats} {requiredSeats === 1 ? "seat" : "seats"}.
            Front rows are business class.
          </p>
          <div className="cabin">
            {toRows(map.data.seats).map(([row, seats]) => (
              <div className={`cabin-row cabin-${seats[0].cabin.toLowerCase()}`} key={row}>
                <span className="row-no">{row}</span>
                {seats.map((seat) => (
                  <button
                    type="button"
                    key={seat.seatNumber}
                    className={`seat${seat.aisleAfter ? " aisle-after" : ""}${seat.extraLegroom ? " legroom" : ""}`}
                    disabled={!seat.available || book.loading}
                    aria-pressed={chosen.has(seat.seatNumber)}
                    aria-label={seatLabel(seat)}
                    title={seatLabel(seat)}
                    onClick={() => toggle(seat)}
                  >
                    {seat.column}
                  </button>
                ))}
              </div>
            ))}
          </div>
          <div className="seatmap-foot">
            <span>
              {selected.length} / {requiredSeats} selected
              {selected.length ? ` · ${selected.map((s) => s.seatNumber).join(", ")}: ${formatPrice(total)}` : ""}
            </span>
            <button type="button" className="btn btn-primary" disabled={selected.length !== requiredSeats || book.loading}
                    onClick={() => book.run()}>
              {book.loading ? "Booking..." : "Book selected seats"}
            </button>
          </div>
        </>
      )}
    </div>
  );
}
