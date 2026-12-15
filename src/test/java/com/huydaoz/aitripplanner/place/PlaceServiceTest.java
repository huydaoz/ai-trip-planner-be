package com.huydaoz.aitripplanner.place;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.user.UserEntity;
import com.huydaoz.aitripplanner.user.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class PlaceServiceTest {
    private PlaceRepository placeRepository;
    private UserRepository userRepository;
    private PlaceService placeService;

    @BeforeEach
    void setUp() {
        placeRepository = mock(PlaceRepository.class);
        userRepository = mock(UserRepository.class);
        placeService = new PlaceService(placeRepository, userRepository);
    }

    @Test
    void createAlwaysMarksPinnedPlaceCustomAndAttributesItsOwner() {
        UUID userId = UUID.randomUUID();
        UserEntity user = new UserEntity(
                userId, "huy@example.com", "hash", "Huy", Instant.now(), Instant.now());
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(placeRepository.save(any(PlaceEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PlaceResponse result = placeService.create(validRequest(), userId);

        assertEquals(PlaceCategory.CAFE, result.category());
        assertEquals("Asia/Ho_Chi_Minh", result.timezoneId());
        assertEquals(new BigDecimal("21.028500"), result.latitude());
        assertEquals(new BigDecimal("105.854200"), result.longitude());
        assertTrue(result.custom());
    }

    @Test
    void rejectsIncompleteOpeningHoursBeforePersisting() {
        UUID userId = UUID.randomUUID();
        PlaceUpsertRequest invalid = new PlaceUpsertRequest(
                "Cafe demo",
                PlaceCategory.CAFE,
                null,
                null,
                "Hanoi",
                null,
                "Asia/Ho_Chi_Minh",
                new BigDecimal("21.028500"),
                new BigDecimal("105.854200"),
                60,
                LocalTime.of(8, 0),
                null,
                null
        );

        ApiException exception = assertThrows(
                ApiException.class,
                () -> placeService.create(invalid, userId)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        assertFalse(exception.getMessage().isBlank());
        verify(userRepository, never()).findById(userId);
        verify(placeRepository, never()).save(any(PlaceEntity.class));
    }

    private PlaceUpsertRequest validRequest() {
        return new PlaceUpsertRequest(
                "Cafe demo",
                PlaceCategory.CAFE,
                null,
                "Hoan Kiem, Hanoi",
                "Hanoi",
                "Hoan Kiem",
                "Asia/Ho_Chi_Minh",
                new BigDecimal("21.028500"),
                new BigDecimal("105.854200"),
                60,
                LocalTime.of(8, 0),
                LocalTime.of(22, 0),
                new BigDecimal("50000")
        );
    }
}
