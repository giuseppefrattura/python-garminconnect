package it.giuseppefrattura.garminservice.client;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OpenMeteoClientTest {

    @Test
    void parsesDailyWeatherAndHandlesErrors() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://archive-api.open-meteo.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenMeteoClient client = new OpenMeteoClient(builder.build());

        String json = """
                {
                  "daily": {
                    "temperature_2m_max": [18.4],
                    "temperature_2m_min": [9.2],
                    "precipitation_sum": [1.5],
                    "wind_speed_10m_max": [22.3]
                  }
                }
                """;
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/archive?latitude=45.46")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        Map<String, Object> weather = client.getDailyWeather(45.46, 9.19, LocalDate.of(2026, 12, 10));
        assertEquals(true, weather.get("available"));
        assertEquals(18.4, weather.get("tempMaxC"));
        assertEquals(1.5, weather.get("precipitationMm"));

        server.reset();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/archive")))
                .andRespond(withServerError());
        Map<String, Object> fallback = client.getDailyWeather(45.46, 9.19, LocalDate.of(2026, 12, 10));
        assertEquals(false, fallback.get("available"));
    }
}
