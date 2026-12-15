CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(320) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT users_email_not_blank CHECK (length(trim(email)) > 0),
    CONSTRAINT users_password_hash_not_blank CHECK (length(trim(password_hash)) > 0),
    CONSTRAINT users_display_name_not_blank CHECK (length(trim(display_name)) > 0)
);

CREATE UNIQUE INDEX users_email_lower_uq ON users (lower(email));

CREATE TABLE places (
    id UUID PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    category VARCHAR(20) NOT NULL,
    description TEXT,
    address VARCHAR(500),
    city VARCHAR(120),
    district VARCHAR(120),
    timezone_id VARCHAR(64) NOT NULL DEFAULT 'Asia/Ho_Chi_Minh',
    latitude NUMERIC(9, 6) NOT NULL,
    longitude NUMERIC(9, 6) NOT NULL,
    average_visit_minutes INTEGER NOT NULL,
    open_time TIME,
    close_time TIME,
    estimated_price NUMERIC(12, 2),
    is_custom BOOLEAN NOT NULL DEFAULT FALSE,
    created_by UUID REFERENCES users (id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT places_name_not_blank CHECK (length(trim(name)) > 0),
    CONSTRAINT places_timezone_not_blank CHECK (length(trim(timezone_id)) > 0),
    CONSTRAINT places_category_valid CHECK (
        category IN ('LANDMARK', 'FOOD', 'CAFE', 'ENTERTAINMENT')
    ),
    CONSTRAINT places_latitude_valid CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT places_longitude_valid CHECK (longitude BETWEEN -180 AND 180),
    CONSTRAINT places_visit_duration_positive CHECK (average_visit_minutes > 0),
    CONSTRAINT places_price_non_negative CHECK (
        estimated_price IS NULL OR estimated_price >= 0
    ),
    CONSTRAINT places_opening_hours_pair CHECK (
        (open_time IS NULL AND close_time IS NULL)
        OR (open_time IS NOT NULL AND close_time IS NOT NULL)
    )
);

CREATE INDEX places_category_city_idx ON places (category, city);
CREATE INDEX places_district_idx ON places (district);

CREATE TABLE trip_buckets (
    id UUID PRIMARY KEY,
    user_id UUID REFERENCES users (id) ON DELETE CASCADE,
    session_key VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT trip_buckets_single_owner CHECK (
        (user_id IS NOT NULL AND session_key IS NULL)
        OR (user_id IS NULL AND session_key IS NOT NULL
            AND length(trim(session_key)) > 0)
    )
);

CREATE UNIQUE INDEX trip_buckets_user_uq
    ON trip_buckets (user_id) WHERE user_id IS NOT NULL;
CREATE UNIQUE INDEX trip_buckets_session_uq
    ON trip_buckets (session_key) WHERE session_key IS NOT NULL;

CREATE TABLE trip_bucket_items (
    bucket_id UUID NOT NULL REFERENCES trip_buckets (id) ON DELETE CASCADE,
    place_id UUID NOT NULL REFERENCES places (id) ON DELETE RESTRICT,
    is_must_visit BOOLEAN NOT NULL DEFAULT FALSE,
    note VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (bucket_id, place_id)
);

CREATE TABLE trips (
    id UUID PRIMARY KEY,
    bucket_id UUID REFERENCES trip_buckets (id) ON DELETE SET NULL,
    user_id UUID REFERENCES users (id) ON DELETE CASCADE,
    session_key VARCHAR(128),
    name VARCHAR(200),
    origin_name VARCHAR(200) NOT NULL,
    origin_latitude NUMERIC(9, 6) NOT NULL,
    origin_longitude NUMERIC(9, 6) NOT NULL,
    start_datetime TIMESTAMPTZ NOT NULL,
    budget_minutes INTEGER NOT NULL,
    transport_mode VARCHAR(20) NOT NULL,
    pace VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    is_over_time BOOLEAN NOT NULL DEFAULT FALSE,
    over_time_minutes INTEGER NOT NULL DEFAULT 0,
    total_distance_meters INTEGER NOT NULL DEFAULT 0,
    total_estimated_minutes INTEGER NOT NULL DEFAULT 0,
    share_token VARCHAR(128) UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT trips_single_owner CHECK (
        (user_id IS NOT NULL AND session_key IS NULL)
        OR (user_id IS NULL AND session_key IS NOT NULL
            AND length(trim(session_key)) > 0)
    ),
    CONSTRAINT trips_origin_name_not_blank CHECK (length(trim(origin_name)) > 0),
    CONSTRAINT trips_origin_latitude_valid CHECK (origin_latitude BETWEEN -90 AND 90),
    CONSTRAINT trips_origin_longitude_valid CHECK (origin_longitude BETWEEN -180 AND 180),
    CONSTRAINT trips_budget_positive CHECK (budget_minutes > 0),
    CONSTRAINT trips_transport_mode_valid CHECK (
        transport_mode IN ('MOTORBIKE', 'CAR', 'WALK_TAXI')
    ),
    CONSTRAINT trips_pace_valid CHECK (pace IN ('RELAXED', 'BALANCED', 'INTENSIVE')),
    CONSTRAINT trips_status_valid CHECK (
        status IN ('DRAFT', 'OPTIMIZED', 'FINALIZED')
    ),
    CONSTRAINT trips_over_time_non_negative CHECK (over_time_minutes >= 0),
    CONSTRAINT trips_distance_non_negative CHECK (total_distance_meters >= 0),
    CONSTRAINT trips_duration_non_negative CHECK (total_estimated_minutes >= 0)
);

CREATE INDEX trips_user_created_idx ON trips (user_id, created_at DESC);
CREATE INDEX trips_session_created_idx ON trips (session_key, created_at DESC)
    WHERE session_key IS NOT NULL;

CREATE TABLE trip_stops (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    place_id UUID NOT NULL REFERENCES places (id) ON DELETE RESTRICT,
    position INTEGER NOT NULL,
    place_name_snapshot VARCHAR(200) NOT NULL,
    address_snapshot VARCHAR(500),
    latitude_snapshot NUMERIC(9, 6) NOT NULL,
    longitude_snapshot NUMERIC(9, 6) NOT NULL,
    is_must_visit BOOLEAN NOT NULL DEFAULT FALSE,
    note VARCHAR(1000),
    visit_duration_minutes INTEGER NOT NULL,
    travel_duration_minutes INTEGER NOT NULL DEFAULT 0,
    distance_from_previous_meters INTEGER NOT NULL DEFAULT 0,
    planned_start_at TIMESTAMPTZ,
    planned_end_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT trip_stops_position_positive CHECK (position > 0),
    CONSTRAINT trip_stops_visit_duration_positive CHECK (visit_duration_minutes > 0),
    CONSTRAINT trip_stops_travel_duration_non_negative CHECK (
        travel_duration_minutes >= 0
    ),
    CONSTRAINT trip_stops_distance_non_negative CHECK (
        distance_from_previous_meters >= 0
    ),
    CONSTRAINT trip_stops_latitude_valid CHECK (latitude_snapshot BETWEEN -90 AND 90),
    CONSTRAINT trip_stops_longitude_valid CHECK (longitude_snapshot BETWEEN -180 AND 180),
    CONSTRAINT trip_stops_planned_times_ordered CHECK (
        planned_start_at IS NULL OR planned_end_at IS NULL
        OR planned_end_at >= planned_start_at
    ),
    CONSTRAINT trip_stops_trip_position_uq UNIQUE (trip_id, position),
    CONSTRAINT trip_stops_trip_id_id_uq UNIQUE (trip_id, id)
);

CREATE INDEX trip_stops_trip_order_idx ON trip_stops (trip_id, position);

CREATE TABLE ai_suggestions (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    suggestion_type VARCHAR(20) NOT NULL,
    target_stop_id UUID,
    suggested_place_id UUID REFERENCES places (id) ON DELETE RESTRICT,
    reason VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    decided_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ai_suggestions_type_valid CHECK (
        suggestion_type IN ('ADD_STOP', 'REMOVE_STOP')
    ),
    CONSTRAINT ai_suggestions_status_valid CHECK (
        status IN ('PENDING', 'ACCEPTED', 'REJECTED')
    ),
    CONSTRAINT ai_suggestions_reason_not_blank CHECK (length(trim(reason)) > 0),
    CONSTRAINT ai_suggestions_target_matches_type CHECK (
        (suggestion_type = 'REMOVE_STOP'
            AND target_stop_id IS NOT NULL
            AND suggested_place_id IS NULL)
        OR (suggestion_type = 'ADD_STOP'
            AND target_stop_id IS NULL
            AND suggested_place_id IS NOT NULL)
    ),
    CONSTRAINT ai_suggestions_target_same_trip_fk
        FOREIGN KEY (trip_id, target_stop_id)
        REFERENCES trip_stops (trip_id, id)
        ON DELETE CASCADE
);

CREATE INDEX ai_suggestions_trip_status_idx
    ON ai_suggestions (trip_id, status, created_at DESC);
