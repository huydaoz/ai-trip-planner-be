ALTER TABLE trip_stops
    ADD COLUMN waiting_minutes INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN opening_hours_conflict BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE trip_stops
    ADD CONSTRAINT trip_stops_waiting_minutes_non_negative
        CHECK (waiting_minutes >= 0);
