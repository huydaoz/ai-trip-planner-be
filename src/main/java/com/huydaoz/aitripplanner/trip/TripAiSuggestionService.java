package com.huydaoz.aitripplanner.trip;

import com.huydaoz.aitripplanner.api.ApiException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class TripAiSuggestionService {
    static final int MAX_SUGGESTIONS = 5;

    private final TripSuggestionContextService contextService;
    private final GeminiTripPlanningClient geminiTripPlanningClient;
    private final TripSuggestionPersistenceService persistenceService;

    public TripAiSuggestionService(
            TripSuggestionContextService contextService,
            GeminiTripPlanningClient geminiTripPlanningClient,
            TripSuggestionPersistenceService persistenceService
    ) {
        this.contextService = contextService;
        this.geminiTripPlanningClient = geminiTripPlanningClient;
        this.persistenceService = persistenceService;
    }

    public List<AiSuggestionResponse> generate(UUID tripId, UUID userId, String sessionKey) {
        TripSuggestionContext context = contextService.getContext(tripId, userId, sessionKey);
        if (context.removableStopIds().isEmpty() && context.addCandidates().isEmpty()) {
            return List.of();
        }

        List<TripSuggestionDraft> drafts =
                geminiTripPlanningClient.suggestChanges(context, MAX_SUGGESTIONS);
        validateDrafts(context, drafts);
        if (drafts.isEmpty()) {
            return List.of();
        }
        return persistenceService.save(tripId, userId, sessionKey, context, drafts);
    }

    private void validateDrafts(TripSuggestionContext context, List<TripSuggestionDraft> drafts) {
        if (drafts == null || drafts.size() > MAX_SUGGESTIONS) {
            throw invalidSuggestions();
        }

        Set<UUID> removeIds = new HashSet<>();
        Set<UUID> addIds = new HashSet<>();
        Set<UUID> allowedRemovals = Set.copyOf(context.removableStopIds());
        Set<UUID> allowedAdditions = context.addCandidates().stream()
                .map(TripSuggestionPlace::placeId)
                .collect(java.util.stream.Collectors.toSet());
        for (TripSuggestionDraft draft : drafts) {
            if (draft == null
                    || draft.reason() == null
                    || draft.reason().isBlank()
                    || draft.reason().length() > 2000) {
                throw invalidSuggestions();
            }
            if (draft.suggestionType() == AiSuggestionType.REMOVE_STOP) {
                if (draft.targetStopId() == null
                        || draft.suggestedPlaceId() != null
                        || !allowedRemovals.contains(draft.targetStopId())
                        || !removeIds.add(draft.targetStopId())) {
                    throw invalidSuggestions();
                }
            } else if (draft.suggestionType() == AiSuggestionType.ADD_STOP) {
                if (draft.targetStopId() != null
                        || draft.suggestedPlaceId() == null
                        || !allowedAdditions.contains(draft.suggestedPlaceId())
                        || !addIds.add(draft.suggestedPlaceId())) {
                    throw invalidSuggestions();
                }
            } else {
                throw invalidSuggestions();
            }
        }
    }

    private ApiException invalidSuggestions() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "AI returned invalid trip suggestions");
    }
}
