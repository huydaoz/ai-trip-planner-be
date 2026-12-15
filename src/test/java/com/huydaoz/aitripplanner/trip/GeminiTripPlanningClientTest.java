package com.huydaoz.aitripplanner.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.huydaoz.aitripplanner.api.ApiException;
import com.huydaoz.aitripplanner.place.PlaceCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeminiTripPlanningClientTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockRestServiceServer server;
    private GeminiTripPlanningClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        builder.baseUrl("https://generativelanguage.googleapis.com/v1beta");
        client = new GeminiTripPlanningClient(
                builder.build(),
                new GeminiProperties(
                        "test-api-key",
                        "gemini-2.5-flash",
                        "https://generativelanguage.googleapis.com/v1beta"
                ),
                objectMapper
        );
    }

    @Test
    void sendsStrictAllowedIdSchemaAndParsesStructuredOrder() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        TripOptimizationContext context = new TripOptimizationContext(
                Instant.parse("2026-12-15T00:00:00Z"),
                300,
                TransportMode.CAR,
                TripPace.BALANCED,
                List.of(stop(firstId), stop(secondId)),
                List.of(new TripOptimizationLeg(null, firstId, true, 1234, 10))
        );
        String modelJson = "{\"orderedPlaceIds\":[\"" + secondId + "\",\"" + firstId + "\"]}";
        String response = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\""
                + modelJson.replace("\\", "\\\\").replace("\"", "\\\"")
                + "\"}]}}]}";

        server.expect(requestTo(
                        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-api-key"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {
                          "generationConfig": {
                            "responseMimeType": "application/json",
                            "responseJsonSchema": {
                              "properties": {
                                "orderedPlaceIds": {
                                  "items": {
                                    "enum": ["%s", "%s"]
                                  }
                                }
                              }
                            }
                          }
                        }
                        """.formatted(firstId, secondId), false))
                .andExpect(jsonPath("$.contents[0].parts[0].text",
                        containsString("\"distanceMeters\":1234")))
                .andExpect(jsonPath("$.contents[0].parts[0].text",
                        not(containsString("\"latitude\""))))
                .andExpect(jsonPath("$.contents[0].parts[0].text",
                        not(containsString("\"note\""))))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        assertEquals(List.of(secondId, firstId), client.orderStops(context));
        server.verify();
    }

    @Test
    void rejectsMalformedModelOutput() {
        UUID placeId = UUID.randomUUID();
        TripOptimizationContext context = new TripOptimizationContext(
                Instant.parse("2026-12-15T00:00:00Z"),
                300,
                TransportMode.CAR,
                TripPace.BALANCED,
                List.of(stop(placeId)),
                List.of()
        );
        server.expect(requestTo(
                        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withSuccess(
                        "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"other\\\":[]}\"}]}}]}",
                        MediaType.APPLICATION_JSON
                ));

        ApiException exception = assertThrows(ApiException.class, () -> client.orderStops(context));

        assertEquals(502, exception.getStatus().value());
        server.verify();
    }

    @Test
    void suggestsOnlyIdsAllowedByTheStructuredSchema() {
        UUID stopId = UUID.randomUUID();
        UUID placeId = UUID.randomUUID();
        TripSuggestionContext context = new TripSuggestionContext(
                Instant.parse("2026-12-15T00:00:00Z"),
                300,
                120,
                0,
                false,
                TransportMode.CAR,
                TripPace.BALANCED,
                List.of(new TripSuggestionStop(
                        stopId,
                        UUID.randomUUID(),
                        "Optional stop",
                        PlaceCategory.LANDMARK,
                        1,
                        false,
                        60,
                        15,
                        0,
                        1000,
                        3500,
                        Instant.parse("2026-12-15T01:15:00Z"),
                        Instant.parse("2026-12-15T02:15:00Z"),
                        false
                )),
                List.of(stopId),
                List.of(new TripSuggestionPlace(
                        placeId,
                        "Lunch place",
                        PlaceCategory.FOOD,
                        45,
                        LocalTime.of(10, 0),
                        LocalTime.of(21, 0),
                        "Asia/Ho_Chi_Minh",
                        new BigDecimal("120000"),
                        500,
                        55,
                        2
                )),
                List.of(stopId)
        );
        String modelJson = "{\"removeSuggestions\":[{\"targetStopId\":\"" + stopId
                + "\",\"reason\":\"Điểm dừng làm tăng quãng vòng.\"}],\"addSuggestions\":[{\"placeId\":\""
                + placeId + "\",\"reason\":\"Quán ăn gần tuyến và còn đủ thời gian.\"}]}";
        String response = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\""
                + modelJson.replace("\\", "\\\\").replace("\"", "\\\"")
                + "\"}]}}]}";

        server.expect(requestTo(
                        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andExpect(content().json("""
                        {
                          "generationConfig": {
                            "responseJsonSchema": {
                              "properties": {
                                "removeSuggestions": {
                                  "items": {
                                    "properties": {
                                      "targetStopId": {"enum": ["%s"]}
                                    }
                                  }
                                },
                                "addSuggestions": {
                                  "items": {
                                    "properties": {
                                      "placeId": {"enum": ["%s"]}
                                    }
                                  }
                                }
                              }
                            }
                          }
                        }
                        """.formatted(stopId, placeId), false))
                .andExpect(jsonPath("$.contents[0].parts[0].text",
                        not(containsString("\"latitude\""))))
                .andExpect(jsonPath("$.contents[0].parts[0].text",
                        not(containsString("\"note\""))))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        assertEquals(List.of(
                new TripSuggestionDraft(
                        AiSuggestionType.REMOVE_STOP,
                        stopId,
                        null,
                        "Điểm dừng làm tăng quãng vòng."
                ),
                new TripSuggestionDraft(
                        AiSuggestionType.ADD_STOP,
                        null,
                        placeId,
                        "Quán ăn gần tuyến và còn đủ thời gian."
                )
        ), client.suggestChanges(context, 5));
        server.verify();
    }

    @Test
    void reportsMissingApiKeyWithoutCallingGemini() {
        GeminiTripPlanningClient unconfiguredClient = new GeminiTripPlanningClient(
                RestClient.builder().baseUrl("https://generativelanguage.googleapis.com/v1beta").build(),
                new GeminiProperties("", "gemini-2.5-flash",
                        "https://generativelanguage.googleapis.com/v1beta"),
                objectMapper
        );
        TripOptimizationContext context = new TripOptimizationContext(
                Instant.parse("2026-12-15T00:00:00Z"),
                300,
                TransportMode.CAR,
                TripPace.BALANCED,
                List.of(stop(UUID.randomUUID())),
                List.of()
        );

        ApiException exception = assertThrows(
                ApiException.class,
                () -> unconfiguredClient.orderStops(context)
        );

        assertEquals(503, exception.getStatus().value());
    }

    private TripOptimizationStop stop(UUID placeId) {
        return new TripOptimizationStop(
                placeId,
                "Cafe",
                PlaceCategory.CAFE,
                45,
                LocalTime.of(8, 0),
                LocalTime.of(22, 0),
                "Asia/Ho_Chi_Minh",
                false
        );
    }
}
