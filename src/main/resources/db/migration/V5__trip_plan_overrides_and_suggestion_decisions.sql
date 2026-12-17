-- V5: Trip-local plan overrides and durable suggestion decisions
-- Allows per-trip modifications to bucket selections (add/remove/must-visit/note)
-- Stores suggestion accept/reject decisions permanently

CREATE TABLE trip_plan_overrides (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    place_id UUID NOT NULL REFERENCES places (id) ON DELETE RESTRICT,
    action VARCHAR(20) NOT NULL,
    must_visit BOOLEAN,
    note VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT trip_plan_overrides_action_valid CHECK (
        action IN ('ADD', 'REMOVE', 'UPDATE')
    ),
    CONSTRAINT trip_plan_overrides_trip_place_uq UNIQUE (trip_id, place_id)
);

CREATE INDEX trip_plan_overrides_trip_idx ON trip_plan_overrides (trip_id);

-- Extend ai_suggestions to store decision permanently
-- (status, decided_at already exist from V1)
-- Add constraint to ensure decision is recorded when status changes
ALTER TABLE ai_suggestions
    ADD CONSTRAINT ai_suggestions_decision_recorded CHECK (
        status = 'PENDING'
        OR (status IN ('ACCEPTED', 'REJECTED') AND decided_at IS NOT NULL)
    );

-- Add index for faster suggestion history lookups
CREATE INDEX ai_suggestions_trip_decided_idx ON ai_suggestions (trip_id, decided_at DESC) WHERE decided_at IS NOT NULL;