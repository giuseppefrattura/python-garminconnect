package it.giuseppefrattura.garminservice.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * JPA entity mapping the {@code cycling_workouts} PostgreSQL table.
 * Unifies cycling rides synchronized from Garmin Connect and Strava.
 */
@Entity
@Table(name = "cycling_workouts")
public class CyclingWorkout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "garmin_activity_id", unique = true)
    private Long garminActivityId;

    @Column(name = "strava_activity_id", unique = true)
    private Long stravaActivityId;

    @Column(name = "source", nullable = false, length = 20)
    private String source;

    @Column(name = "activity_name", length = 255)
    private String activityName;

    @Column(name = "sport_type", length = 50)
    private String sportType;

    @Column(name = "workout_date", nullable = false)
    private LocalDate workoutDate;

    @Column(name = "workout_time", nullable = false)
    private LocalTime workoutTime;

    @Column(name = "duration_sec", precision = 10, scale = 2)
    private BigDecimal durationSec = BigDecimal.ZERO;

    @Column(name = "moving_duration_sec", precision = 10, scale = 2)
    private BigDecimal movingDurationSec = BigDecimal.ZERO;

    @Column(name = "distance_km", precision = 8, scale = 2)
    private BigDecimal distanceKm = BigDecimal.ZERO;

    @Column(name = "elevation_gain_m", precision = 8, scale = 1)
    private BigDecimal elevationGainM = BigDecimal.ZERO;

    @Column(name = "avg_speed_kmh", precision = 6, scale = 2)
    private BigDecimal avgSpeedKmh;

    @Column(name = "max_speed_kmh", precision = 6, scale = 2)
    private BigDecimal maxSpeedKmh;

    @Column(name = "avg_cadence_rpm")
    private Integer avgCadenceRpm;

    @Column(name = "max_cadence_rpm")
    private Integer maxCadenceRpm;

    @Column(name = "avg_hr_bpm")
    private Integer avgHrBpm;

    @Column(name = "max_hr_bpm")
    private Integer maxHrBpm;

    @Column(name = "avg_power_watts")
    private Integer avgPowerWatts;

    @Column(name = "max_power_watts")
    private Integer maxPowerWatts;

    @Column(name = "normalized_power_watts")
    private Integer normalizedPowerWatts;

    @Column(name = "ftp_watts")
    private Integer ftpWatts;

    @Column(name = "intensity_factor", precision = 5, scale = 3)
    private BigDecimal intensityFactor;

    @Column(name = "variability_index", precision = 5, scale = 3)
    private BigDecimal variabilityIndex;

    @Column(name = "training_stress_score", precision = 6, scale = 1)
    private BigDecimal trainingStressScore;

    @Column(name = "work_kj", precision = 8, scale = 1)
    private BigDecimal workKj;

    @Column(name = "vam_mh")
    private Integer vamMh;

    @Column(name = "suffer_score")
    private Integer sufferScore;

    @Column(name = "calories")
    private Integer calories;

    @Column(name = "aerobic_te", precision = 4, scale = 2)
    private BigDecimal aerobicTe;

    @Column(name = "anaerobic_te", precision = 4, scale = 2)
    private BigDecimal anaerobicTe;

    @Column(name = "gear_name", length = 120)
    private String gearName;

    @Column(name = "zone_1_mins", precision = 6, scale = 2)
    private BigDecimal zone1Mins = BigDecimal.ZERO;

    @Column(name = "zone_2_mins", precision = 6, scale = 2)
    private BigDecimal zone2Mins = BigDecimal.ZERO;

    @Column(name = "zone_3_mins", precision = 6, scale = 2)
    private BigDecimal zone3Mins = BigDecimal.ZERO;

    @Column(name = "zone_4_mins", precision = 6, scale = 2)
    private BigDecimal zone4Mins = BigDecimal.ZERO;

    @Column(name = "zone_5_mins", precision = 6, scale = 2)
    private BigDecimal zone5Mins = BigDecimal.ZERO;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getGarminActivityId() { return garminActivityId; }
    public void setGarminActivityId(Long garminActivityId) { this.garminActivityId = garminActivityId; }

    public Long getStravaActivityId() { return stravaActivityId; }
    public void setStravaActivityId(Long stravaActivityId) { this.stravaActivityId = stravaActivityId; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getActivityName() { return activityName; }
    public void setActivityName(String activityName) { this.activityName = activityName; }

    public String getSportType() { return sportType; }
    public void setSportType(String sportType) { this.sportType = sportType; }

    public LocalDate getWorkoutDate() { return workoutDate; }
    public void setWorkoutDate(LocalDate workoutDate) { this.workoutDate = workoutDate; }

    public LocalTime getWorkoutTime() { return workoutTime; }
    public void setWorkoutTime(LocalTime workoutTime) { this.workoutTime = workoutTime; }

    public BigDecimal getDurationSec() { return durationSec; }
    public void setDurationSec(BigDecimal durationSec) { this.durationSec = durationSec; }

    public BigDecimal getMovingDurationSec() { return movingDurationSec; }
    public void setMovingDurationSec(BigDecimal movingDurationSec) { this.movingDurationSec = movingDurationSec; }

    public BigDecimal getDistanceKm() { return distanceKm; }
    public void setDistanceKm(BigDecimal distanceKm) { this.distanceKm = distanceKm; }

    public BigDecimal getElevationGainM() { return elevationGainM; }
    public void setElevationGainM(BigDecimal elevationGainM) { this.elevationGainM = elevationGainM; }

    public BigDecimal getAvgSpeedKmh() { return avgSpeedKmh; }
    public void setAvgSpeedKmh(BigDecimal avgSpeedKmh) { this.avgSpeedKmh = avgSpeedKmh; }

    public BigDecimal getMaxSpeedKmh() { return maxSpeedKmh; }
    public void setMaxSpeedKmh(BigDecimal maxSpeedKmh) { this.maxSpeedKmh = maxSpeedKmh; }

    public Integer getAvgCadenceRpm() { return avgCadenceRpm; }
    public void setAvgCadenceRpm(Integer avgCadenceRpm) { this.avgCadenceRpm = avgCadenceRpm; }

    public Integer getMaxCadenceRpm() { return maxCadenceRpm; }
    public void setMaxCadenceRpm(Integer maxCadenceRpm) { this.maxCadenceRpm = maxCadenceRpm; }

    public Integer getAvgHrBpm() { return avgHrBpm; }
    public void setAvgHrBpm(Integer avgHrBpm) { this.avgHrBpm = avgHrBpm; }

    public Integer getMaxHrBpm() { return maxHrBpm; }
    public void setMaxHrBpm(Integer maxHrBpm) { this.maxHrBpm = maxHrBpm; }

    public Integer getAvgPowerWatts() { return avgPowerWatts; }
    public void setAvgPowerWatts(Integer avgPowerWatts) { this.avgPowerWatts = avgPowerWatts; }

    public Integer getMaxPowerWatts() { return maxPowerWatts; }
    public void setMaxPowerWatts(Integer maxPowerWatts) { this.maxPowerWatts = maxPowerWatts; }

    public Integer getNormalizedPowerWatts() { return normalizedPowerWatts; }
    public void setNormalizedPowerWatts(Integer normalizedPowerWatts) { this.normalizedPowerWatts = normalizedPowerWatts; }

    public Integer getFtpWatts() { return ftpWatts; }
    public void setFtpWatts(Integer ftpWatts) { this.ftpWatts = ftpWatts; }

    public BigDecimal getIntensityFactor() { return intensityFactor; }
    public void setIntensityFactor(BigDecimal intensityFactor) { this.intensityFactor = intensityFactor; }

    public BigDecimal getVariabilityIndex() { return variabilityIndex; }
    public void setVariabilityIndex(BigDecimal variabilityIndex) { this.variabilityIndex = variabilityIndex; }

    public BigDecimal getTrainingStressScore() { return trainingStressScore; }
    public void setTrainingStressScore(BigDecimal trainingStressScore) { this.trainingStressScore = trainingStressScore; }

    public BigDecimal getWorkKj() { return workKj; }
    public void setWorkKj(BigDecimal workKj) { this.workKj = workKj; }

    public Integer getVamMh() { return vamMh; }
    public void setVamMh(Integer vamMh) { this.vamMh = vamMh; }

    public Integer getSufferScore() { return sufferScore; }
    public void setSufferScore(Integer sufferScore) { this.sufferScore = sufferScore; }

    public Integer getCalories() { return calories; }
    public void setCalories(Integer calories) { this.calories = calories; }

    public BigDecimal getAerobicTe() { return aerobicTe; }
    public void setAerobicTe(BigDecimal aerobicTe) { this.aerobicTe = aerobicTe; }

    public BigDecimal getAnaerobicTe() { return anaerobicTe; }
    public void setAnaerobicTe(BigDecimal anaerobicTe) { this.anaerobicTe = anaerobicTe; }

    public String getGearName() { return gearName; }
    public void setGearName(String gearName) { this.gearName = gearName; }

    public BigDecimal getZone1Mins() { return zone1Mins; }
    public void setZone1Mins(BigDecimal zone1Mins) { this.zone1Mins = zone1Mins; }

    public BigDecimal getZone2Mins() { return zone2Mins; }
    public void setZone2Mins(BigDecimal zone2Mins) { this.zone2Mins = zone2Mins; }

    public BigDecimal getZone3Mins() { return zone3Mins; }
    public void setZone3Mins(BigDecimal zone3Mins) { this.zone3Mins = zone3Mins; }

    public BigDecimal getZone4Mins() { return zone4Mins; }
    public void setZone4Mins(BigDecimal zone4Mins) { this.zone4Mins = zone4Mins; }

    public BigDecimal getZone5Mins() { return zone5Mins; }
    public void setZone5Mins(BigDecimal zone5Mins) { this.zone5Mins = zone5Mins; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
