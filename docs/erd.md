# AI Trip Planner — ERD & database schema (T02)

Schema targets PostgreSQL and evolves through the Flyway migrations in
`src/main/resources/db/migration/` (`V1`–`V5`).

```mermaid
erDiagram
    USERS o|--o| TRIP_BUCKETS : owns
    USERS o|--o{ TRIPS : owns
    USERS o|--o{ PLACES : creates
    TRIP_BUCKETS ||--o{ TRIP_BUCKET_ITEMS : contains
    PLACES ||--o{ TRIP_BUCKET_ITEMS : selected
    TRIP_BUCKETS o|--o{ TRIPS : seeds
    TRIPS ||--o{ TRIP_STOPS : contains
    TRIPS ||--o{ TRIP_PLACE_OVERRIDES : adjusts
    PLACES ||--o{ TRIP_PLACE_OVERRIDES : selected
    PLACES ||--o{ TRIP_STOPS : planned_as
    TRIPS ||--o{ AI_SUGGESTIONS : generates
    TRIP_STOPS o|--o{ AI_SUGGESTIONS : targets
    PLACES o|--o{ AI_SUGGESTIONS : suggested
```

`TRIP_BUCKET_ITEMS` is an explicit join table: a bucket can contain many places,
and each selected place needs its own `is_must_visit` flag and private note.
`TRIP_PLACE_OVERRIDES` records accepted additions/removals per trip, not per
shared bucket, so a decision cannot change another draft's selection.
`TRIP_STOPS` stores a snapshot of the place name, address, and coordinates so a
later place edit does not silently change an existing plan. Its duration,
sequence, and calculated travel values belong to the trip, not the catalogue.

## Tables and invariants

- `users`: account identity and BCrypt password hash; email uniqueness is
  case-insensitive.
- `places`: real or user-pinned place, one of `LANDMARK`, `FOOD`, `CAFE`, or
  `ENTERTAINMENT`; coordinates, visit duration, opening window, and estimated
  price are validated by database constraints. Custom places may be created by
  a guest, so `created_by` is optional.
- `trip_buckets`: one active bucket per authenticated user or guest session.
  Exactly one of `user_id` and `session_key` identifies its owner.
- `trip_bucket_items`: selected place plus must-visit flag and note.
- `trip_place_overrides`: trip-specific `ADD`/`REMOVE` decisions layered over
  the bucket selection; it preserves the bucket as a reusable starting point.
- `trips`: constraints and current aggregate results for a plan. `user_id` or
  `session_key` identifies its owner; `bucket_id` is optional so a trip can
  outlive its source bucket. Status progresses from `DRAFT` to `OPTIMIZED` when
  an itinerary is calculated, then to `FINALIZED` when the user confirms it.
- `trip_stops`: ordered itinerary with place snapshot, visit duration, planned
  times, and backend-computed distance/travel duration. Must-visit is copied
  from the effective trip selection; visit duration can be adjusted per trip.
- `ai_suggestions`: structured `ADD_STOP` / `REMOVE_STOP` records with a reason
  and review status. An add suggestion must reference a place already in the
  database; a pending remove suggestion targets a stop. Decided remove
  suggestions retain a stop ID/name snapshot after the itinerary rows are
  recalculated. The service rejects removal of a must-visit stop.

The service must also verify that a trip and its source bucket belong to the
same user/session; this cross-row ownership invariant is not expressible as a
simple foreign key.

Times are stored as PostgreSQL `timestamptz` (UTC instants at the API boundary).
Opening and closing times are local `time` values; `timezone_id` stores the
place's IANA timezone for availability checks. A null opening/closing pair
means hours were not supplied, not that the place is always open. Overnight
hours (closing time earlier than opening time) are allowed and must be handled
by the availability service.

Refresh-token persistence and revocation are defined in `V2`; subsequent
migrations add itinerary estimate fields, Hanoi seed data, and trip-local
suggestion decisions.
