CREATE TABLE trip_place_overrides (
    trip_id UUID NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    place_id UUID NOT NULL REFERENCES places (id) ON DELETE RESTRICT,
    action VARCHAR(10) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (trip_id, place_id),
    CONSTRAINT trip_place_overrides_action_valid
        CHECK (action IN ('ADD', 'REMOVE'))
);

CREATE INDEX trip_place_overrides_trip_action_idx
    ON trip_place_overrides (trip_id, action);

ALTER TABLE ai_suggestions
    ADD COLUMN target_stop_id_snapshot UUID,
    ADD COLUMN target_stop_name_snapshot VARCHAR(200);

ALTER TABLE ai_suggestions
    DROP CONSTRAINT ai_suggestions_target_matches_type;

ALTER TABLE ai_suggestions
    ADD CONSTRAINT ai_suggestions_target_matches_type CHECK (
        (
            suggestion_type = 'REMOVE_STOP'
            AND suggested_place_id IS NULL
            AND (
                (
                    target_stop_id IS NOT NULL
                    AND target_stop_id_snapshot IS NULL
                    AND target_stop_name_snapshot IS NULL
                )
                OR (
                    target_stop_id IS NULL
                    AND status IN ('ACCEPTED', 'REJECTED')
                    AND target_stop_id_snapshot IS NOT NULL
                    AND target_stop_name_snapshot IS NOT NULL
                )
            )
        )
        OR (
            suggestion_type = 'ADD_STOP'
            AND target_stop_id IS NULL
            AND target_stop_id_snapshot IS NULL
            AND target_stop_name_snapshot IS NULL
            AND suggested_place_id IS NOT NULL
        )
    );
