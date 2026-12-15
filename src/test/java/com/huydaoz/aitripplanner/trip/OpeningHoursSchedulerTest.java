package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class OpeningHoursSchedulerTest {
    private final OpeningHoursScheduler scheduler = new OpeningHoursScheduler();

    @Test
    void waitsForNextOpeningAndIncludesWaitInSchedule() {
        Instant arrival = Instant.parse("2026-12-20T01:00:00Z");

        OpeningHoursSchedule result = scheduler.schedule(
                arrival,
                60,
                LocalTime.of(9, 0),
                LocalTime.of(17, 0),
                "Asia/Ho_Chi_Minh"
        );

        assertFalse(result.conflict());
        assertEquals(60, result.waitingMinutes());
        assertEquals(Instant.parse("2026-12-20T02:00:00Z"), result.plannedStart());
        assertEquals(Instant.parse("2026-12-20T03:00:00Z"), result.plannedEnd());
    }

    @Test
    void returnsConflictWhenVisitCannotFitInOpeningWindow() {
        OpeningHoursSchedule result = scheduler.schedule(
                Instant.parse("2026-12-20T01:00:00Z"),
                180,
                LocalTime.of(8, 0),
                LocalTime.of(10, 0),
                "Asia/Ho_Chi_Minh"
        );

        assertTrue(result.conflict());
        assertNull(result.plannedStart());
        assertNull(result.plannedEnd());
        assertEquals(Instant.parse("2026-12-20T04:00:00Z"), result.departureForNextStop());
    }

    @Test
    void supportsOvernightOpeningWindows() {
        OpeningHoursSchedule result = scheduler.schedule(
                Instant.parse("2026-12-20T12:00:00Z"),
                90,
                LocalTime.of(20, 0),
                LocalTime.of(2, 0),
                "Asia/Ho_Chi_Minh"
        );

        assertFalse(result.conflict());
        assertEquals(60, result.waitingMinutes());
        assertEquals(Instant.parse("2026-12-20T13:00:00Z"), result.plannedStart());
        assertEquals(Instant.parse("2026-12-20T14:30:00Z"), result.plannedEnd());
    }
}
