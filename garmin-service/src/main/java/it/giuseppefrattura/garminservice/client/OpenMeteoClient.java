package it.giuseppefrattura.garminservice.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * HTTP client for historical outdoor activity weather via Open-Meteo Archive API.
 */
@Component
public class OpenMeteoClient {

    private static final Logger log = LoggerFactory.getLogger(OpenMeteoClient.class);

    private final RestClient restClient;

    @Autowired
    public OpenMeteoClient(
            @Value("${garmin.weather.openmeteo-url:https://archive-api.open-meteo.com}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    OpenMeteoClient(RestClient restClient) {
        this.restClient = restClient;
    }

    public Map<String, Object> getDailyWeather(double lat, double lon, LocalDate date) {
        String isoDate = (date != null ? date : LocalDate.now().minusDays(1)).toString();
        try {
            Map<String, Object> body = restClient.get()
                    .uri("/v1/archive?latitude={lat}&longitude={lon}&start_date={start}&end_date={end}&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,wind_speed_10m_max&timezone=auto",
                            lat, lon, isoDate, isoDate)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (body == null || !(body.get("daily") instanceof Map<?, ?> daily)) {
                return Map.of("available", false, "date", isoDate, "message", "Nessun dato meteo disponibile.");
            }

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("available", true);
            out.put("date", isoDate);
            out.put("latitude", lat);
            out.put("longitude", lon);
            out.put("tempMaxC", firstNumber(daily.get("temperature_2m_max")));
            out.put("tempMinC", firstNumber(daily.get("temperature_2m_min")));
            out.put("precipitationMm", firstNumber(daily.get("precipitation_sum")));
            out.put("windMaxKmh", firstNumber(daily.get("wind_speed_10m_max")));
            return out;
        } catch (Exception ex) {
            log.warn("Open-Meteo weather lookup failed for ({}, {}) on {}: {}", lat, lon, isoDate, ex.getMessage());
            return Map.of(
                    "available", false,
                    "date", isoDate,
                    "message", "Servizio meteo temporaneamente non raggiungibile."
            );
        }
    }

    private static Double firstNumber(Object listObj) {
        if (listObj instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Number n) {
            return Math.round(n.doubleValue() * 10.0) / 10.0;
        }
        return null;
    }
}
