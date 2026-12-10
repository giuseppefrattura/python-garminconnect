package it.giuseppefrattura.garminservice.client;

import it.giuseppefrattura.garminservice.dto.StravaActivityDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * HTTP client for Strava API v3 with automatic OAuth2 refresh-token renewal.
 */
@Component
public class StravaClient {

    private static final Logger log = LoggerFactory.getLogger(StravaClient.class);

    private static final Set<String> CYCLING_TYPES = Set.of(
            "Ride", "VirtualRide", "MountainBikeRide", "GravelRide",
            "EBikeRide", "EMountainBikeRide", "Handcycle", "Velomobile"
    );

    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;
    private volatile String refreshToken;
    private String accessToken;
    private Instant tokenExpiry = Instant.EPOCH;
    private final Map<String, String> gearNameCache = new ConcurrentHashMap<>();

    @Autowired
    public StravaClient(
            @Value("${garmin.strava.base-url:https://www.strava.com}") String baseUrl,
            @Value("${garmin.strava.client-id:}") String clientId,
            @Value("${garmin.strava.client-secret:}") String clientSecret,
            @Value("${garmin.strava.refresh-token:}") String refreshToken) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(15000);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
        this.clientId = clientId != null ? clientId.trim() : "";
        this.clientSecret = clientSecret != null ? clientSecret.trim() : "";
        this.refreshToken = refreshToken != null ? refreshToken.trim() : "";
    }

    StravaClient(RestClient restClient, String clientId, String clientSecret, String refreshToken) {
        this.restClient = restClient;
        this.clientId = clientId != null ? clientId.trim() : "";
        this.clientSecret = clientSecret != null ? clientSecret.trim() : "";
        this.refreshToken = refreshToken != null ? refreshToken.trim() : "";
    }

    public boolean isConfigured() {
        return !clientId.isBlank() && !clientSecret.isBlank() && !refreshToken.isBlank();
    }

    public synchronized String getAccessToken() {
        if (!isConfigured()) {
            throw new IllegalStateException("Strava API credentials are not configured");
        }
        if (accessToken != null && Instant.now().isBefore(tokenExpiry)) {
            return accessToken;
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);

        Map<String, Object> tokenResponse = restClient.post()
                .uri("/oauth/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (tokenResponse == null || !(tokenResponse.get("access_token") instanceof String token) || token.isBlank()) {
            throw new IllegalStateException("Strava returned an empty access token");
        }
        this.accessToken = token;
        if (tokenResponse.get("expires_at") instanceof Number expiresAt) {
            this.tokenExpiry = Instant.ofEpochSecond(expiresAt.longValue()).minusSeconds(60);
        } else {
            this.tokenExpiry = Instant.now().plusSeconds(3600);
        }
        if (tokenResponse.get("refresh_token") instanceof String newRefresh && !newRefresh.isBlank()) {
            this.refreshToken = newRefresh;
        }
        log.debug("Refreshed Strava OAuth2 access token");
        return accessToken;
    }

    public List<StravaActivityDto> getCyclingActivities(LocalDate startDate, LocalDate endDate) {
        if (!isConfigured()) {
            return Collections.emptyList();
        }
        long afterEpoch = startDate.atStartOfDay(ZoneOffset.UTC).toEpochSecond();
        long beforeEpoch = endDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toEpochSecond();
        String token = getAccessToken();

        List<StravaActivityDto> activities = restClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/v3/athlete/activities")
                        .queryParam("after", afterEpoch)
                        .queryParam("before", beforeEpoch)
                        .queryParam("per_page", 100)
                        .build())
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (activities == null || activities.isEmpty()) {
            return Collections.emptyList();
        }
        return activities.stream()
                .filter(StravaClient::isCyclingActivity)
                .toList();
    }

    public String resolveGearName(String gearId) {
        if (gearId == null || gearId.isBlank() || !isConfigured()) {
            return null;
        }
        String cached = gearNameCache.get(gearId);
        if (cached != null) {
            return cached;
        }
        try {
            String token = getAccessToken();
            Map<String, Object> gear = restClient.get()
                    .uri("/api/v3/gear/{gearId}", gearId)
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (gear != null && gear.get("name") instanceof String gearName && !gearName.isBlank()) {
                gearNameCache.put(gearId, gearName);
                return gearName;
            }
        } catch (Exception ex) {
            log.warn("Could not resolve Strava gear {}: {}", gearId, ex.getMessage());
        }
        return gearId;
    }

    private static boolean isCyclingActivity(StravaActivityDto activity) {
        if (activity == null) {
            return false;
        }
        if (activity.sportType() != null && CYCLING_TYPES.contains(activity.sportType())) {
            return true;
        }
        return activity.type() != null && CYCLING_TYPES.contains(activity.type());
    }
}
