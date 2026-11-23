package it.giuseppefrattura.garminservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Maps a single Garmin activity as returned by the proxy.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ActivityDto(
        @JsonProperty("activityId") Long activityId,
        @JsonProperty("activityName") String activityName,
        @JsonProperty("activityType") ActivityTypeDto activityType,
        @JsonProperty("startTimeLocal") String startTimeLocal,
        @JsonProperty("duration") Double duration,
        @JsonProperty("calories") Integer calories,
        @JsonProperty("averageHR") Integer averageHR,
        @JsonProperty("maxHR") Integer maxHR,
        @JsonProperty("aerobicTrainingEffect") Double aerobicTrainingEffect,
        @JsonProperty("anaerobicTrainingEffect") Double anaerobicTrainingEffect,
        @JsonProperty("movingDuration") Double movingDuration,
        @JsonProperty("distance") Double distance,
        @JsonProperty("elevationGain") Double elevationGain,
        @JsonProperty("averageSpeed") Double averageSpeed,
        @JsonProperty("maxSpeed") Double maxSpeed,
        @JsonProperty("averageBikingCadenceInRevPerMinute") Double averageBikingCadenceInRevPerMinute,
        @JsonProperty("maxBikingCadenceInRevPerMinute") Double maxBikingCadenceInRevPerMinute,
        @JsonProperty("avgPower") Double avgPower,
        @JsonProperty("maxPower") Double maxPower,
        @JsonProperty("normPower") Double normPower,
        @JsonProperty("trainingStressScore") Double trainingStressScore,
        @JsonProperty("intensityFactor") Double intensityFactor
) {
    public ActivityDto(
            Long activityId,
            String activityName,
            ActivityTypeDto activityType,
            String startTimeLocal,
            Double duration,
            Integer calories,
            Integer averageHR,
            Integer maxHR,
            Double aerobicTrainingEffect,
            Double anaerobicTrainingEffect) {
        this(activityId, activityName, activityType, startTimeLocal, duration,
                calories, averageHR, maxHR, aerobicTrainingEffect, anaerobicTrainingEffect,
                null, null, null, null, null, null, null, null, null, null, null, null);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ActivityTypeDto(
            @JsonProperty("typeKey") String typeKey
    ) {}
}
