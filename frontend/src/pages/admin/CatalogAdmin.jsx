import { useState } from "react";
import AirportPicker from "../../components/AirportPicker.jsx";
import { EmptyState, Field, FormPanel } from "../../components/ui.jsx";
import { flightsApi } from "../../lib/endpoints.js";
import { formatDateTime, formatPrice, localInputToUtcIso } from "../../lib/format.js";
import { useAction } from "../../lib/useAction.js";
import { useAsync } from "../../lib/useAsync.js";

/** Cities, airports, airplanes and flights (ADMIN or AIRLINE_BUSINESS). */
export default function CatalogAdmin() {
  const cities = useAsync(() => flightsApi.listCities(), []);
  const airports = useAsync(() => flightsApi.listAirports(), []);
  const airplanes = useAsync(() => flightsApi.listAirplanes(), []);

  return (
    <div className="stack">
      <CityForm onCreated={cities.reload} />
      <CityList cities={cities.data ?? []} reload={cities.reload} />
      <AirportForm cities={cities.data ?? []} onCreated={airports.reload} />
      <AirportList airports={airports.data ?? []} cities={cities.data ?? []} reload={airports.reload} />
      <AirplaneForm onCreated={airplanes.reload} />
      <FlightForm airplanes={airplanes.data ?? []} />
      <FlightList />
    </div>
  );
}

function CityForm({ onCreated }) {
  const [name, setName] = useState("");
  const save = useAction(async () => {
    const city = await flightsApi.createCity(name.trim());
    setName("");
    onCreated();
    return `Added ${city.name}.`;
  });
  return (
    <FormPanel title="Add a city" onSubmit={(e) => { e.preventDefault(); save.run(); }}
               loading={save.loading} error={save.error} success={save.success} submitLabel="Add city">
      <Field label="City name">
        <input required maxLength={100} value={name} onChange={(e) => setName(e.target.value)} placeholder="Pune" />
      </Field>
    </FormPanel>
  );
}

function CityList({ cities, reload }) {
  const [editingId, setEditingId] = useState(null);
  const [name, setName] = useState("");
  const update = useAction(async () => {
    const updated = await flightsApi.updateCity(editingId, name.trim());
    setEditingId(null);
    setName("");
    reload();
    return `Updated city to ${updated.name}.`;
  });
  const remove = useAction(async (id) => {
    await flightsApi.deleteCity(id);
    reload();
    return "City deleted.";
  });

  return (
    <section className="panel">
      <h3 className="panel-title">Manage cities</h3>
      {cities.length === 0 ? <EmptyState title="No cities added yet" /> : (
        <div className="stack">
          {cities.map((city) => (
            <div className="admin-list-row" key={city.id}>
              {editingId === city.id ? (
                <form className="admin-inline-form" onSubmit={(e) => { e.preventDefault(); update.run(); }}>
                  <input aria-label="City name" required maxLength={100} value={name} onChange={(e) => setName(e.target.value)} />
                  <button className="btn btn-primary" disabled={update.loading}>Save</button>
                  <button type="button" className="btn" onClick={() => setEditingId(null)}>Cancel</button>
                </form>
              ) : (
                <>
                  <span>{city.name}</span>
                  <div className="admin-row-actions">
                    <button type="button" className="btn" onClick={() => { setEditingId(city.id); setName(city.name); }}>Rename</button>
                    <button type="button" className="btn btn-danger" disabled={remove.loading}
                      onClick={() => { if (window.confirm(`Delete ${city.name}? A city with airports cannot be deleted.`)) remove.run(city.id); }}>
                      Delete
                    </button>
                  </div>
                </>
              )}
            </div>
          ))}
        </div>
      )}
      {update.error && <p className="note note-bad" role="alert">{update.error}</p>}
      {remove.error && <p className="note note-bad" role="alert">{remove.error}</p>}
      {update.success && <p className="note note-ok" role="status">{update.success}</p>}
      {remove.success && <p className="note note-ok" role="status">{remove.success}</p>}
    </section>
  );
}

function AirportForm({ cities, onCreated }) {
  const [form, setForm] = useState({ name: "", code: "", address: "", cityId: "" });
  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));
  const save = useAction(async () => {
    const airport = await flightsApi.createAirport({
      name: form.name.trim(),
      code: form.code.trim() || null,
      address: form.address.trim() || null,
      cityId: Number(form.cityId),
    });
    setForm({ name: "", code: "", address: "", cityId: "" });
    onCreated();
    return `Added ${airport.name} in ${airport.cityName}.`;
  });
  return (
    <FormPanel title="Add an airport" description="Passengers find airports by name or city, so use the full official name."
               onSubmit={(e) => { e.preventDefault(); save.run(); }}
               loading={save.loading} error={save.error} success={save.success} submitLabel="Add airport">
      <div className="form-grid">
        <Field label="Airport name"><input required maxLength={150} value={form.name} onChange={set("name")} /></Field>
        <Field label="IATA code" hint="Three letters, optional">
          <input maxLength={3} pattern="[A-Za-z]{3}" title="Three letters, for example PNQ" value={form.code}
                 onChange={set("code")} placeholder="PNQ" />
        </Field>
        <Field label="City">
          <select required value={form.cityId} onChange={set("cityId")}>
            <option value="">Choose a city</option>
            {cities.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </Field>
        <Field label="Address"><input maxLength={255} value={form.address} onChange={set("address")} placeholder="Optional" /></Field>
      </div>
    </FormPanel>
  );
}

function AirportList({ airports, cities, reload }) {
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState({});
  const update = useAction(async () => {
    const updated = await flightsApi.updateAirport(editingId, {
      name: form.name.trim(),
      code: form.code.trim() || null,
      address: form.address.trim() || null,
      cityId: Number(form.cityId),
    });
    setEditingId(null);
    reload();
    return `Updated ${updated.name}.`;
  });
  const remove = useAction(async (id) => {
    await flightsApi.deleteAirport(id);
    reload();
    return "Airport deleted.";
  });

  return (
    <section className="panel">
      <h3 className="panel-title">Manage airports</h3>
      {airports.length === 0 ? <EmptyState title="No airports added yet" /> : (
        <div className="stack">
          {airports.map((airport) => (
            <div className="admin-list-row" key={airport.id}>
              {editingId === airport.id ? (
                <form className="admin-edit-grid" onSubmit={(e) => { e.preventDefault(); update.run(); }}>
                  <input aria-label="Airport name" required maxLength={150} value={form.name ?? ""} onChange={(e) => setForm((f) => ({ ...f, name: e.target.value }))} />
                  <input aria-label="IATA code" maxLength={3} pattern="[A-Za-z]{3}" value={form.code ?? ""} onChange={(e) => setForm((f) => ({ ...f, code: e.target.value }))} />
                  <input aria-label="Address" maxLength={255} value={form.address ?? ""} onChange={(e) => setForm((f) => ({ ...f, address: e.target.value }))} />
                  <select aria-label="City" required value={form.cityId ?? ""} onChange={(e) => setForm((f) => ({ ...f, cityId: e.target.value }))}>
                    <option value="">Choose a city</option>
                    {cities.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                  </select>
                  <button className="btn btn-primary" disabled={update.loading}>Save</button>
                  <button type="button" className="btn" onClick={() => setEditingId(null)}>Cancel</button>
                </form>
              ) : (
                <>
                  <span>
                    <strong>{airport.name}</strong> {airport.code ? `(${airport.code})` : ""}
                    <small className="admin-row-sub">{airport.cityName}{airport.address ? ` · ${airport.address}` : ""}</small>
                  </span>
                  <div className="admin-row-actions">
                    <button type="button" className="btn" onClick={() => {
                      setEditingId(airport.id);
                      setForm({ name: airport.name, code: airport.code ?? "", address: airport.address ?? "", cityId: String(airport.cityId) });
                    }}>Edit</button>
                    <button type="button" className="btn btn-danger" disabled={remove.loading}
                      onClick={() => { if (window.confirm(`Delete ${airport.name}? An airport used by flights cannot be deleted.`)) remove.run(airport.id); }}>
                      Delete
                    </button>
                  </div>
                </>
              )}
            </div>
          ))}
        </div>
      )}
      {update.error && <p className="note note-bad" role="alert">{update.error}</p>}
      {remove.error && <p className="note note-bad" role="alert">{remove.error}</p>}
      {update.success && <p className="note note-ok" role="status">{update.success}</p>}
      {remove.success && <p className="note note-ok" role="status">{remove.success}</p>}
    </section>
  );
}

function AirplaneForm({ onCreated }) {
  const [form, setForm] = useState({ modelNumber: "", capacity: "" });
  const save = useAction(async () => {
    const plane = await flightsApi.createAirplane({
      modelNumber: form.modelNumber.trim(),
      capacity: form.capacity ? Number(form.capacity) : null,
    });
    setForm({ modelNumber: "", capacity: "" });
    onCreated();
    return `Added ${plane.modelNumber} with ${plane.capacity} seats.`;
  });
  return (
    <FormPanel title="Add an airplane" description="A flight starts with as many seats as its airplane has."
               onSubmit={(e) => { e.preventDefault(); save.run(); }}
               loading={save.loading} error={save.error} success={save.success} submitLabel="Add airplane">
      <div className="form-grid">
        <Field label="Model"><input required maxLength={100} value={form.modelNumber}
               onChange={(e) => setForm((f) => ({ ...f, modelNumber: e.target.value }))} placeholder="Airbus A321" /></Field>
        <Field label="Seats" hint="Defaults to 200 when empty">
          <input type="number" min="1" max="1000" value={form.capacity}
                 onChange={(e) => setForm((f) => ({ ...f, capacity: e.target.value }))} />
        </Field>
      </div>
    </FormPanel>
  );
}


function utcIsoToLocalInput(value) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "";
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60000);
  return local.toISOString().slice(0, 16);
}

function FlightList() {
  const flights = useAsync(() => flightsApi.searchFlights({ sortBy: "departureTime", order: "asc", size: 100 }), []);
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState({});
  const update = useAction(async () => {
    if (new Date(form.arrivalTime) <= new Date(form.departureTime)) {
      throw new Error("Arrival must be later than departure.");
    }
    const updated = await flightsApi.updateFlight(editingId, {
      departureTime: localInputToUtcIso(form.departureTime),
      arrivalTime: localInputToUtcIso(form.arrivalTime),
      price: Number(form.price),
      boardingGate: form.boardingGate,
    });
    setEditingId(null);
    flights.reload();
    return `Updated flight ${updated.flightNumber}.`;
  });

  return (
    <section className="panel">
      <h3 className="panel-title">Manage flights</h3>
      {flights.loading && !flights.data && <p className="muted">Loading flights...</p>}
      {flights.error && <p className="note note-bad" role="alert">{flights.error}</p>}
      {flights.data?.length === 0 && <EmptyState title="No flights added yet" />}
      {flights.data?.map((flight) => (
        <div className="admin-list-row" key={flight.id}>
          {editingId === flight.id ? (
            <form className="admin-flight-edit" onSubmit={(e) => { e.preventDefault(); update.run(); }}>
              <strong>{flight.flightNumber}</strong>
              <label>Departure<input required type="datetime-local" value={form.departureTime} onChange={(e) => setForm((f) => ({ ...f, departureTime: e.target.value }))} /></label>
              <label>Arrival<input required type="datetime-local" value={form.arrivalTime} onChange={(e) => setForm((f) => ({ ...f, arrivalTime: e.target.value }))} /></label>
              <label>Fare<input required type="number" min="0.01" step="0.01" value={form.price} onChange={(e) => setForm((f) => ({ ...f, price: e.target.value }))} /></label>
              <label>Gate<input maxLength={20} value={form.boardingGate} onChange={(e) => setForm((f) => ({ ...f, boardingGate: e.target.value }))} /></label>
              <div className="admin-row-actions">
                <button className="btn btn-primary" disabled={update.loading}>Save</button>
                <button type="button" className="btn" onClick={() => setEditingId(null)}>Cancel</button>
              </div>
            </form>
          ) : (
            <>
              <span>
                <strong>{flight.flightNumber}</strong> · {flight.departureAirport.cityName} to {flight.arrivalAirport.cityName}
                <small className="admin-row-sub">
                  {formatDateTime(flight.departureTime)} → {formatDateTime(flight.arrivalTime)} · {formatPrice(flight.price)} · {flight.availableSeats}/{flight.totalSeats} seats available
                  {flight.boardingGate ? ` · Gate ${flight.boardingGate}` : ""}
                </small>
              </span>
              <div className="admin-row-actions">
                <button type="button" className="btn" onClick={() => {
                  setEditingId(flight.id);
                  setForm({
                    departureTime: utcIsoToLocalInput(flight.departureTime),
                    arrivalTime: utcIsoToLocalInput(flight.arrivalTime),
                    price: String(flight.price),
                    boardingGate: flight.boardingGate ?? "",
                  });
                }}>Edit</button>
              </div>
            </>
          )}
        </div>
      ))}
      {update.error && <p className="note note-bad" role="alert">{update.error}</p>}
      {update.success && <p className="note note-ok" role="status">{update.success}</p>}
    </section>
  );
}

function FlightForm({ airplanes }) {
  const empty = { flightNumber: "", airplaneId: "", departureTime: "", arrivalTime: "", price: "", boardingGate: "" };
  const [form, setForm] = useState(empty);
  const [from, setFrom] = useState(null);
  const [to, setTo] = useState(null);
  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  const save = useAction(async () => {
    if (!from || !to) throw new Error("Choose both a departure and an arrival airport.");
    const flight = await flightsApi.createFlight({
      flightNumber: form.flightNumber.trim(),
      airplaneId: Number(form.airplaneId),
      departureAirportId: from.id,
      arrivalAirportId: to.id,
      departureTime: localInputToUtcIso(form.departureTime),
      arrivalTime: localInputToUtcIso(form.arrivalTime),
      price: Number(form.price),
      boardingGate: form.boardingGate.trim() || null,
    });
    setForm(empty);
    setFrom(null);
    setTo(null);
    return `Added flight ${flight.flightNumber} with ${flight.totalSeats} seats.`;
  });

  return (
    <FormPanel title="Add a flight" description="Times are entered in your local time."
               onSubmit={(e) => { e.preventDefault(); save.run(); }}
               loading={save.loading} error={save.error} success={save.success} submitLabel="Add flight">
      <div className="form-grid">
        <Field label="Flight number"><input required maxLength={20} value={form.flightNumber} onChange={set("flightNumber")} placeholder="AI-202" /></Field>
        <Field label="Airplane">
          <select required value={form.airplaneId} onChange={set("airplaneId")}>
            <option value="">Choose an airplane</option>
            {airplanes.map((p) => <option key={p.id} value={p.id}>{p.modelNumber} ({p.capacity} seats)</option>)}
          </select>
        </Field>
        <AirportPicker label="From" value={from} onChange={setFrom} />
        <AirportPicker label="To" value={to} onChange={setTo} />
        <Field label="Departure"><input required type="datetime-local" value={form.departureTime} onChange={set("departureTime")} /></Field>
        <Field label="Arrival"><input required type="datetime-local" value={form.arrivalTime} onChange={set("arrivalTime")} /></Field>
        <Field label="Fare"><input required type="number" min="0.01" step="0.01" value={form.price} onChange={set("price")} /></Field>
        <Field label="Gate"><input maxLength={20} value={form.boardingGate} onChange={set("boardingGate")} placeholder="Optional" /></Field>
      </div>
    </FormPanel>
  );
}
