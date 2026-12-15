package com.huydaoz.aitripplanner.trip;

import java.time.Instant;

public record OpeningHoursSchedule(
        Instant plannedStart,
        Instant plannedEnd,
        Instant departureForNextStop,
        int waitingMinutes,
        boolean conflict
) {
}
