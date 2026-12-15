package com.huydaoz.aitripplanner.trip;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.UUID;

public record TripStopUpdateRequest(
        @NotEmpty List<@NotNull @Valid StopUpdate> stops
) {
    public record StopUpdate(
            @NotNull UUID stopId,
            @NotNull @Positive Integer visitDurationMinutes
    ) {
    }
}
