package com.huydaoz.aitripplanner.place;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalTime;

public record PlaceUpsertRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull PlaceCategory category,
        @Size(max = 5000) String description,
        @Size(max = 500) String address,
        @Size(max = 120) String city,
        @Size(max = 120) String district,
        @NotBlank @Size(max = 64) String timezoneId,
        @NotNull
        @DecimalMin("-90.0")
        @DecimalMax("90.0")
        @Digits(integer = 3, fraction = 6) BigDecimal latitude,
        @NotNull
        @DecimalMin("-180.0")
        @DecimalMax("180.0")
        @Digits(integer = 3, fraction = 6) BigDecimal longitude,
        @NotNull @Positive Integer averageVisitMinutes,
        LocalTime openTime,
        LocalTime closeTime,
        @DecimalMin("0.0") @Digits(integer = 10, fraction = 2) BigDecimal estimatedPrice
) {
}
