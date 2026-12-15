package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.place.PlaceEntity;

public record TripPlanPlaceSelection(
        PlaceEntity place,
        boolean mustVisit,
        String note
) {
}
