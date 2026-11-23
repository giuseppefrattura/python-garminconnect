package it.giuseppefrattura.garminservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Maps a single activity returned by Strava API v3 ({@code /api/v3/athlete/activities}).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record StravaActivityDto(
        @JsonProperty("id") Long id,
        @JsonProperty("name") String name,
        @JsonProperty("type") String type,
        @JsonProperty("sport_type") String sportType,
        @JsonProperty("start_date_local") String startDateLocal,
        @JsonProperty("distance") Double distance,
        @JsonProperty("moving_time") Integer movingTime,
        @JsonProperty("elapsed_time") Integer elapsedTime,
        @JsonProperty("total_elevation_gain") Double totalElevationGain,
        @JsonProperty("average_speed") Double averageSpeed,
        @JsonProperty("max_speed") Double maxSpeed,
        @JsonProperty("average_cadence") Double averageCadence,
        @JsonProperty("average_watts") Double averageWatts,
        @JsonProperty("max_watts") Integer maxWatts,
        @JsonProperty("weighted_average_watts") Integer weightedAverageWatts,
        @JsonProperty("kilojoules") Double kilojoules,
        @JsonProperty("device_watts") Boolean deviceWatts,
        @JsonProperty("has_heartrate") Boolean hasHeartrate,
        @JsonProperty("average_heartrate") Double averageHeartrate,
        @JsonProperty("max_heartrate") Double maxHeartrate,
        @JsonProperty("suffer_score") Integer sufferScore,
        @JsonProperty("calories") Double calories,
        @JsonProperty("gear_id") String gearId,
        @JsonProperty("trainer") Boolean trainer
) {}
