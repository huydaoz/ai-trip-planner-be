package com.huydaoz.aitripplanner.trip;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record TripConstraintsRequest(
        @Size(max = 200) String name,
        @NotBlank @Size(max = 200) String originName,
        @NotNull
        @DecimalMin("-90.0")
        @DecimalMax("90.0")
        @Digits(integer = 3, fraction = 6) BigDecimal originLatitude,
        @NotNull
        @DecimalMin("-180.0")
        @DecimalMax("180.0")
        @Digits(integer = 3, fraction = 6) BigDecimal originLongitude,
        @NotNull OffsetDateTime startDatetime,
        @NotNull @Positive Integer budgetMinutes,
        @NotNull TransportMode transportMode,
        @NotNull TripPace pace
) {
}
