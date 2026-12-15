package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.bucket.TripBucketItemEntity;
import com.huydaoz.aitripplanner.bucket.TripBucketItemRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripPlanSelectionService {
    private final TripBucketItemRepository bucketItemRepository;
    private final TripPlanOverrideRepository overrideRepository;

    public TripPlanSelectionService(
            TripBucketItemRepository bucketItemRepository,
            TripPlanOverrideRepository overrideRepository
    ) {
        this.bucketItemRepository = bucketItemRepository;
        this.overrideRepository = overrideRepository;
    }

    @Transactional(readOnly = true)
    public List<TripPlanPlaceSelection> getSelections(TripEntity trip) {
        Map<UUID, TripPlanPlaceSelection> selections = new LinkedHashMap<>();
        if (trip.getBucket() != null) {
            List<TripBucketItemEntity> bucketItems =
                    bucketItemRepository.findAllByBucketId(trip.getBucket().getId());
            bucketItems.forEach(item -> selections.put(
                    item.getPlace().getId(),
                    new TripPlanPlaceSelection(item.getPlace(), item.isMustVisit(), item.getNote())
            ));
        }

        for (TripPlanOverrideEntity override : overrideRepository.findAllByTripId(trip.getId())) {
            UUID placeId = override.getPlace().getId();
            if (override.getAction() == TripPlanOverrideAction.REMOVE) {
                selections.remove(placeId);
            } else {
                selections.putIfAbsent(
                        placeId,
                        new TripPlanPlaceSelection(override.getPlace(), false, null)
                );
            }
        }
        return List.copyOf(selections.values());
    }

    @Transactional(readOnly = true)
    public boolean matchesStops(TripEntity trip, List<TripStopEntity> stops) {
        List<TripPlanPlaceSelection> selections = getSelections(trip);
        if (selections.size() != stops.size()) {
            return false;
        }
        Map<UUID, TripPlanPlaceSelection> selectionsByPlaceId = new LinkedHashMap<>();
        selections.forEach(selection -> selectionsByPlaceId.put(selection.place().getId(), selection));
        Set<UUID> stopPlaceIds = stops.stream()
                .map(stop -> stop.getPlace().getId())
                .collect(java.util.stream.Collectors.toSet());
        if (stopPlaceIds.size() != stops.size() || !stopPlaceIds.equals(selectionsByPlaceId.keySet())) {
            return false;
        }
        return stops.stream().allMatch(stop -> {
            TripPlanPlaceSelection selection = selectionsByPlaceId.get(stop.getPlace().getId());
            return selection != null
                    && selection.mustVisit() == stop.isMustVisit()
                    && Objects.equals(selection.note(), stop.getNote());
        });
    }
}
