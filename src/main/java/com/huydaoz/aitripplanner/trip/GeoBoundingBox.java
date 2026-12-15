package com.huydaoz.aitripplanner.trip;

import java.math.BigDecimal;

public record GeoBoundingBox(
        BigDecimal minLatitude,
        BigDecimal maxLatitude,
        BigDecimal minLongitude,
        BigDecimal maxLongitude
) {
}
