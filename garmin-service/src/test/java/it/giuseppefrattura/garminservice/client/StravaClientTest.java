package it.giuseppefrattura.garminservice.client;

import it.giuseppefrattura.garminservice.dto.StravaActivityDto;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class StravaClientTest {

    @Test
    void isConfiguredReturnsFalseWhenAnyCredentialBlank() {
        StravaClient unconfigured = new StravaClient(RestClient.builder().build(), "", "secret", "refresh");
        assertFalse(unconfigured.isConfigured());
        assertThrows(IllegalStateException.class, unconfigured::getAccessToken);
        assertTrue(unconfigured.getCyclingActivities(LocalDate.now().minusDays(7), LocalDate.now()).isEmpty());
    }

    @Test
    void refreshesTokenFiltersCyclingAndResolvesGear() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://www.strava.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        StravaClient client = new StravaClient(builder.build(), "123", "sec", "ref-old");
        assertTrue(client.isConfigured());

        long futureExpiry = (System.currentTimeMillis() / 1000L) + 7200L;
        server.expect(requestTo("https://www.strava.com/oauth/token"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andRespond(withSuccess(
                        """
                        {
                          "access_token": "tok-new",
                          "refresh_token": "ref-new",
                          "expires_at": %d
                        }
                        """.formatted(futureExpiry),
                        MediaType.APPLICATION_JSON
                ));

        server.expect(requestTo(containsString("https://www.strava.com/api/v3/athlete/activities")))
                .andExpect(method(org.springframework.http.HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer tok-new"))
                .andRespond(withSuccess(
                        """
                        [
                          {
                            "id": 9001,
                            "name": "Giro Lago",
                            "type": "Ride",
                            "sport_type": "GravelRide",
                            "start_date_local": "2026-11-20T09:00:00Z",
                            "distance": 45000.0,
                            "moving_time": 5400,
                            "elapsed_time": 5600,
                            "total_elevation_gain": 620.0,
                            "average_speed": 8.33,
                            "max_speed": 14.5,
                            "average_cadence": 84.0,
                            "average_watts": 195.0,
                            "max_watts": 540,
                            "weighted_average_watts": 215,
                            "kilojoules": 1053.0,
                            "average_heartrate": 148.0,
                            "max_heartrate": 176.0,
                            "suffer_score": 88,
                            "gear_id": "b123"
                          },
                          {
                            "id": 9002,
                            "name": "Corsa Parco",
                            "type": "Run",
                            "sport_type": "Run",
                            "start_date_local": "2026-11-21T07:30:00Z"
                          }
                        ]
                        """,
                        MediaType.APPLICATION_JSON
                ));

        server.expect(requestTo("https://www.strava.com/api/v3/gear/b123"))
                .andExpect(method(org.springframework.http.HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer tok-new"))
                .andRespond(withSuccess(
                        """
                        {"id": "b123", "name": "Canyon Grail CF SL"}
                        """,
                        MediaType.APPLICATION_JSON
                ));

        List<StravaActivityDto> rides = client.getCyclingActivities(
                LocalDate.of(2026, 11, 15),
                LocalDate.of(2026, 11, 22)
        );

        assertEquals(1, rides.size());
        assertEquals(9001L, rides.get(0).id());
        assertEquals("GravelRide", rides.get(0).sportType());
        assertEquals(215, rides.get(0).weightedAverageWatts());

        String gear = client.resolveGearName("b123");
        assertEquals("Canyon Grail CF SL", gear);
        // Second lookup uses in-memory cache (no additional HTTP call expected)
        assertEquals("Canyon Grail CF SL", client.resolveGearName("b123"));

        server.verify();
    }
}
