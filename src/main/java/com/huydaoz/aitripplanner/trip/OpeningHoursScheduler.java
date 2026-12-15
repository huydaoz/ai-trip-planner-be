package com.huydaoz.aitripplanner.trip;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.springframework.stereotype.Component;

@Component
public class OpeningHoursScheduler {

    public OpeningHoursSchedule schedule(
            Instant arrival,
            int visitDurationMinutes,
            LocalTime openTime,
            LocalTime closeTime,
            String timezoneId
    ) {
        if (openTime == null && closeTime == null) {
            Instant end = arrival.plus(Duration.ofMinutes(visitDurationMinutes));
            return new OpeningHoursSchedule(arrival, end, end, 0, false);
        }

        ZoneId timezone = ZoneId.of(timezoneId);
        ZonedDateTime localArrival = arrival.atZone(timezone);
        LocalDate arrivalDate = localArrival.toLocalDate();

        for (int dayOffset = 0; dayOffset <= 2; dayOffset++) {
            LocalDate openingDate = arrivalDate.plusDays(dayOffset);
            ZonedDateTime opening = openingDate.atTime(openTime).atZone(timezone);
            ZonedDateTime closing = closingDateTime(openingDate, openTime, closeTime, timezone);
            ZonedDateTime start = localArrival.isAfter(opening) ? localArrival : opening;
            ZonedDateTime end = start.plusMinutes(visitDurationMinutes);

            if (!end.isAfter(closing)) {
                Instant startInstant = start.toInstant();
                Instant endInstant = end.toInstant();
                int waitingMinutes = roundUpMinutes(Duration.between(arrival, startInstant));
                return new OpeningHoursSchedule(startInstant, endInstant, endInstant, waitingMinutes, false);
            }
        }

        Instant estimatedEnd = arrival.plus(Duration.ofMinutes(visitDurationMinutes));
        return new OpeningHoursSchedule(null, null, estimatedEnd, 0, true);
    }

    private ZonedDateTime closingDateTime(
            LocalDate openingDate,
            LocalTime openTime,
            LocalTime closeTime,
            ZoneId timezone
    ) {
        if (closeTime.equals(openTime)) {
            return openingDate.plusDays(1).atTime(closeTime).atZone(timezone);
        }
        LocalDate closingDate = closeTime.isBefore(openTime)
                ? openingDate.plusDays(1)
                : openingDate;
        return closingDate.atTime(closeTime).atZone(timezone);
    }

    private int roundUpMinutes(Duration duration) {
        long seconds = duration.getSeconds();
        long minutes = seconds / 60;
        if (seconds % 60 != 0 || duration.getNano() > 0) {
            minutes++;
        }
        return Math.toIntExact(minutes);
    }
}
