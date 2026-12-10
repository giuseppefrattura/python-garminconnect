package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.client.GarminProxyClient;
import it.giuseppefrattura.garminservice.client.StravaClient;
import it.giuseppefrattura.garminservice.dto.ActivityDto;
import it.giuseppefrattura.garminservice.dto.HrZoneDto;
import it.giuseppefrattura.garminservice.dto.StravaActivityDto;
import it.giuseppefrattura.garminservice.model.CyclingWorkout;
import it.giuseppefrattura.garminservice.repository.CyclingWorkoutRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Business logic for synchronizing, merging, enriching, and persisting cycling
 * workouts from both Garmin Connect and Strava API.
 */
@Service
public class CyclingService {

    private static final Logger log = LoggerFactory.getLogger(CyclingService.class);

    public static final String SOURCE_GARMIN = "GARMIN";
    public static final String SOURCE_STRAVA = "STRAVA";
    public static final String SOURCE_BOTH = "BOTH";

    private static final String KEY_STATUS = "status";
    private static final String VALUE_SUCCESS = "success";
    private static final String CYCLING_TYPE = "cycling";
    private static final long MATCH_TOLERANCE_SECONDS = 300L;

    private final GarminProxyClient garminProxy;
    private final StravaClient stravaClient;
    private final CyclingWorkoutRepository repository;
    private final BiometricsAnalyticsService biometricsService;
    private final AtomicInteger currentFtpWatts;

    public CyclingService(
            GarminProxyClient garminProxy,
            StravaClient stravaClient,
            CyclingWorkoutRepository repository,
            BiometricsAnalyticsService biometricsService,
            @Value("${garmin.cycling.default-ftp:200}") int defaultFtpWatts) {
        this.garminProxy = garminProxy;
        this.stravaClient = stravaClient;
        this.repository = repository;
        this.biometricsService = biometricsService;
        this.currentFtpWatts = new AtomicInteger(defaultFtpWatts > 0 ? defaultFtpWatts : 200);
    }

    private record GarminCyclingRecord(
            ActivityDto activity,
            LocalDateTime startTime,
            Map<Integer, Double> zonesMins
    ) {}

    private record StravaCyclingRecord(
            StravaActivityDto activity,
            LocalDateTime startTime,
            String gearName
    ) {}

    /**
     * Fetch cycling workouts from both Garmin Connect and Strava, deduplicate/merge
     * overlapping rides (±5 min), compute derived cycling metrics, and upsert into DB.
     */
    @Transactional
    public Map<String, Object> syncCyclingWorkouts(int days, Integer ftpOverride) {
        if (ftpOverride != null && ftpOverride > 0) {
            currentFtpWatts.set(ftpOverride);
        }

        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(Math.max(1, days));

        List<GarminCyclingRecord> garminRecords = fetchGarminRides(start, today);
        List<StravaCyclingRecord> stravaRecords = fetchStravaRides(start, today);

        List<CyclingWorkout> synced = mergeAndPersist(garminRecords, stravaRecords);
        Map<String, Integer> sourceCounts = countBySource(synced);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("period", Map.of("from", start.toString(), "to", today.toString()));
        data.put("garminFetched", garminRecords.size());
        data.put("stravaFetched", stravaRecords.size());
        data.put("stravaConfigured", stravaClient.isConfigured());
        data.put("mergedCount", sourceCounts.getOrDefault(SOURCE_BOTH, 0));
        data.put("savedCount", synced.size());
        data.put("ftpWatts", currentFtpWatts.get());
        data.put("sourceCounts", sourceCounts);

        return Map.of(KEY_STATUS, VALUE_SUCCESS, "data", data);
    }

    /**
     * Return all persisted cycling workouts sorted newest first.
     */
    public List<CyclingWorkout> getWorkoutsFromDb() {
        return repository.findAllByOrderByWorkoutDateDescWorkoutTimeDesc();
    }

    /**
     * Return full dashboard overview including rider weight/W/kg, aggregated KPIs,
     * HR zones distribution, and workout entries.
     */
    public Map<String, Object> getCyclingOverview() {
        List<CyclingWorkout> workouts = getWorkoutsFromDb();
        Double riderWeightKg = resolveLatestRiderWeight();
        int ftp = currentFtpWatts.get();
        Double ftpWattsPerKg = (riderWeightKg != null && riderWeightKg > 0)
                ? round2(ftp / riderWeightKg)
                : null;

        Map<String, Object> summary = buildSummary(workouts, riderWeightKg);
        List<Map<String, Object>> workoutMaps = workouts.stream()
                .map(w -> toWorkoutDtoMap(w, riderWeightKg))
                .toList();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put(KEY_STATUS, VALUE_SUCCESS);
        response.put("stravaConfigured", stravaClient.isConfigured());
        response.put("ftpWatts", ftp);
        response.put("riderWeightKg", riderWeightKg);
        response.put("ftpWattsPerKg", ftpWattsPerKg);
        response.put("summary", summary);
        response.put("workouts", workoutMaps);
        return response;
    }

    /**
     * Update current FTP and recalculate IF and TSS on stored workouts with NP.
     */
    @Transactional
    public Map<String, Object> updateFtp(int newFtpWatts) {
        currentFtpWatts.set(newFtpWatts);
        List<CyclingWorkout> workouts = getWorkoutsFromDb();
        for (CyclingWorkout workout : workouts) {
            recomputePowerMetricsForFtp(workout, newFtpWatts);
            repository.save(workout);
        }
        return getCyclingOverview();
    }

    private List<GarminCyclingRecord> fetchGarminRides(LocalDate start, LocalDate end) {
        try {
            List<ActivityDto> raw = garminProxy.getActivitiesByDate(start.toString(), end.toString(), CYCLING_TYPE);
            if (raw == null || raw.isEmpty()) {
                return Collections.emptyList();
            }
            List<GarminCyclingRecord> result = new ArrayList<>();
            for (ActivityDto act : raw) {
                LocalDateTime startTime = parseDateTime(act.startTimeLocal());
                if (startTime != null) {
                    result.add(new GarminCyclingRecord(act, startTime, fetchGarminZones(act.activityId())));
                }
            }
            return result;
        } catch (Exception ex) {
            log.warn("Failed to fetch Garmin cycling activities: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private Map<Integer, Double> fetchGarminZones(Long activityId) {
        Map<Integer, Double> zones = new LinkedHashMap<>();
        for (int z = 1; z <= 5; z++) {
            zones.put(z, 0.0);
        }
        if (activityId == null) {
            return zones;
        }
        try {
            List<HrZoneDto> hrZones = garminProxy.getHrZones(activityId);
            if (hrZones != null) {
                for (HrZoneDto hz : hrZones) {
                    if (hz.zoneNumber() != null && zones.containsKey(hz.zoneNumber())) {
                        double secs = hz.secsInZone() != null ? hz.secsInZone() : 0.0;
                        zones.put(hz.zoneNumber(), secs / 60.0);
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("HR zones fetch failed for cycling activity {}: {}", activityId, ex.getMessage());
        }
        return zones;
    }

    private List<StravaCyclingRecord> fetchStravaRides(LocalDate start, LocalDate end) {
        if (!stravaClient.isConfigured()) {
            return Collections.emptyList();
        }
        try {
            List<StravaActivityDto> raw = stravaClient.getCyclingActivities(start, end);
            if (raw == null || raw.isEmpty()) {
                return Collections.emptyList();
            }
            List<StravaCyclingRecord> result = new ArrayList<>();
            for (StravaActivityDto act : raw) {
                LocalDateTime startTime = parseDateTime(act.startDateLocal());
                if (startTime != null) {
                    String gearName = stravaClient.resolveGearName(act.gearId());
                    result.add(new StravaCyclingRecord(act, startTime, gearName));
                }
            }
            return result;
        } catch (Exception ex) {
            log.warn("Failed to fetch Strava cycling activities: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private List<CyclingWorkout> mergeAndPersist(
            List<GarminCyclingRecord> garminRecords,
            List<StravaCyclingRecord> stravaRecords) {
        Set<Integer> matchedStravaIndices = new HashSet<>();
        List<CyclingWorkout> saved = new ArrayList<>();

        for (GarminCyclingRecord garmin : garminRecords) {
            int matchIdx = findMatchingStravaIndex(garmin.startTime(), stravaRecords, matchedStravaIndices);
            StravaCyclingRecord matchedStrava = null;
            if (matchIdx >= 0) {
                matchedStravaIndices.add(matchIdx);
                matchedStrava = stravaRecords.get(matchIdx);
            }
            CyclingWorkout entity = upsertWorkout(garmin, matchedStrava);
            saved.add(repository.save(entity));
        }

        for (int i = 0; i < stravaRecords.size(); i++) {
            if (!matchedStravaIndices.contains(i)) {
                CyclingWorkout entity = upsertWorkout(null, stravaRecords.get(i));
                saved.add(repository.save(entity));
            }
        }
        return saved;
    }

    private static int findMatchingStravaIndex(
            LocalDateTime garminStart,
            List<StravaCyclingRecord> stravaRecords,
            Set<Integer> usedIndices) {
        int bestIdx = -1;
        long bestDiff = Long.MAX_VALUE;
        for (int i = 0; i < stravaRecords.size(); i++) {
            if (usedIndices.contains(i)) {
                continue;
            }
            long diffSeconds = Math.abs(Duration.between(garminStart, stravaRecords.get(i).startTime()).toSeconds());
            if (diffSeconds <= MATCH_TOLERANCE_SECONDS && diffSeconds < bestDiff) {
                bestDiff = diffSeconds;
                bestIdx = i;
            }
        }
        return bestIdx;
    }

    private CyclingWorkout upsertWorkout(GarminCyclingRecord garmin, StravaCyclingRecord strava) {
        CyclingWorkout entity = findExistingEntity(garmin, strava).orElseGet(CyclingWorkout::new);
        applyIdentityFields(entity, garmin, strava);
        applyMovementMetrics(entity, garmin, strava);
        applyPhysiologicalAndPowerMetrics(entity, garmin, strava);
        return entity;
    }

    private Optional<CyclingWorkout> findExistingEntity(GarminCyclingRecord garmin, StravaCyclingRecord strava) {
        if (garmin != null && garmin.activity().activityId() != null) {
            Optional<CyclingWorkout> byGarmin = repository.findByGarminActivityId(garmin.activity().activityId());
            if (byGarmin.isPresent()) {
                return byGarmin;
            }
        }
        if (strava != null && strava.activity().id() != null) {
            return repository.findByStravaActivityId(strava.activity().id());
        }
        return Optional.empty();
    }

    private void applyIdentityFields(CyclingWorkout entity, GarminCyclingRecord garmin, StravaCyclingRecord strava) {
        boolean hasGarmin = garmin != null;
        boolean hasStrava = strava != null;

        if (hasGarmin && hasStrava) {
            entity.setSource(SOURCE_BOTH);
            entity.setGarminActivityId(garmin.activity().activityId());
            entity.setStravaActivityId(strava.activity().id());
        } else if (hasGarmin) {
            entity.setSource(SOURCE_GARMIN);
            entity.setGarminActivityId(garmin.activity().activityId());
        } else {
            entity.setSource(SOURCE_STRAVA);
            entity.setStravaActivityId(strava.activity().id());
        }

        LocalDateTime startTime = hasGarmin ? garmin.startTime() : strava.startTime();
        entity.setWorkoutDate(startTime.toLocalDate());
        entity.setWorkoutTime(startTime.toLocalTime().withNano(0));

        String garminName = hasGarmin ? garmin.activity().activityName() : null;
        String stravaName = hasStrava ? strava.activity().name() : null;
        entity.setActivityName(firstNonBlank(garminName, stravaName, "Cycling"));

        String garminType = hasGarmin && garmin.activity().activityType() != null
                ? garmin.activity().activityType().typeKey()
                : null;
        String stravaType = hasStrava
                ? firstNonBlank(strava.activity().sportType(), strava.activity().type(), null)
                : null;
        entity.setSportType(firstNonBlank(garminType, stravaType, CYCLING_TYPE));
        if (hasStrava && strava.gearName() != null) {
            entity.setGearName(strava.gearName());
        }
    }

    private void applyMovementMetrics(CyclingWorkout entity, GarminCyclingRecord garmin, StravaCyclingRecord strava) {
        ActivityDto g = garmin != null ? garmin.activity() : null;
        StravaActivityDto s = strava != null ? strava.activity() : null;

        Double durationSec = firstPositive(g != null ? g.duration() : null,
                s != null && s.elapsedTime() != null ? s.elapsedTime().doubleValue() : null);
        Double movingSec = firstPositive(g != null ? g.movingDuration() : null,
                s != null && s.movingTime() != null ? s.movingTime().doubleValue() : null);
        if (movingSec == null) {
            movingSec = durationSec;
        }

        Double distanceM = firstNonNull(g != null ? g.distance() : null, s != null ? s.distance() : null);
        double distanceKm = distanceM != null ? distanceM / 1000.0 : 0.0;
        Double elevationM = firstNonNull(g != null ? g.elevationGain() : null, s != null ? s.totalElevationGain() : null);

        Double avgSpeedMps = firstPositive(g != null ? g.averageSpeed() : null, s != null ? s.averageSpeed() : null);
        Double avgSpeedKmh = avgSpeedMps != null ? avgSpeedMps * 3.6 : computeSpeedKmh(distanceKm, movingSec);
        Double maxSpeedMps = firstPositive(g != null ? g.maxSpeed() : null, s != null ? s.maxSpeed() : null);
        Double maxSpeedKmh = maxSpeedMps != null ? maxSpeedMps * 3.6 : null;

        entity.setDurationSec(toScale(durationSec != null ? durationSec : 0.0, 2));
        entity.setMovingDurationSec(toScale(movingSec != null ? movingSec : 0.0, 2));
        entity.setDistanceKm(toScale(distanceKm, 2));
        entity.setElevationGainM(toScale(elevationM != null ? elevationM : 0.0, 1));
        entity.setAvgSpeedKmh(avgSpeedKmh != null ? toScale(avgSpeedKmh, 2) : null);
        entity.setMaxSpeedKmh(maxSpeedKmh != null ? toScale(maxSpeedKmh, 2) : null);
        entity.setVamMh(computeVam(elevationM, movingSec));
    }

    private void applyPhysiologicalAndPowerMetrics(
            CyclingWorkout entity,
            GarminCyclingRecord garmin,
            StravaCyclingRecord strava) {
        ActivityDto g = garmin != null ? garmin.activity() : null;
        StravaActivityDto s = strava != null ? strava.activity() : null;

        entity.setAvgCadenceRpm(toPositiveInt(g != null ? g.averageBikingCadenceInRevPerMinute() : null,
                s != null ? s.averageCadence() : null));
        entity.setMaxCadenceRpm(toPositiveInt(g != null ? g.maxBikingCadenceInRevPerMinute() : null, null));
        entity.setAvgHrBpm(toPositiveInt(g != null && g.averageHR() != null ? g.averageHR().doubleValue() : null,
                s != null ? s.averageHeartrate() : null));
        entity.setMaxHrBpm(toPositiveInt(g != null && g.maxHR() != null ? g.maxHR().doubleValue() : null,
                s != null ? s.maxHeartrate() : null));

        Integer calories = firstNonNull(g != null ? g.calories() : null,
                s != null && s.calories() != null ? (int) Math.round(s.calories()) : null);
        entity.setCalories(calories);
        entity.setSufferScore(s != null ? s.sufferScore() : null);
        entity.setAerobicTe(g != null && g.aerobicTrainingEffect() != null ? toScale(g.aerobicTrainingEffect(), 2) : null);
        entity.setAnaerobicTe(g != null && g.anaerobicTrainingEffect() != null ? toScale(g.anaerobicTrainingEffect(), 2) : null);

        applyHrZones(entity, garmin);
        applyPowerAndLoadMetrics(entity, g, s);
    }

    private void applyHrZones(CyclingWorkout entity, GarminCyclingRecord garmin) {
        Map<Integer, Double> zones = garmin != null ? garmin.zonesMins() : Collections.emptyMap();
        entity.setZone1Mins(toScale(zones.getOrDefault(1, 0.0), 2));
        entity.setZone2Mins(toScale(zones.getOrDefault(2, 0.0), 2));
        entity.setZone3Mins(toScale(zones.getOrDefault(3, 0.0), 2));
        entity.setZone4Mins(toScale(zones.getOrDefault(4, 0.0), 2));
        entity.setZone5Mins(toScale(zones.getOrDefault(5, 0.0), 2));
    }

    private void applyPowerAndLoadMetrics(CyclingWorkout entity, ActivityDto g, StravaActivityDto s) {
        Integer avgPower = toPositiveInt(g != null ? g.avgPower() : null, s != null ? s.averageWatts() : null);
        Integer maxPower = toPositiveInt(g != null ? g.maxPower() : null,
                s != null && s.maxWatts() != null ? s.maxWatts().doubleValue() : null);
        Integer np = toPositiveInt(g != null ? g.normPower() : null,
                s != null && s.weightedAverageWatts() != null ? s.weightedAverageWatts().doubleValue() : null);
        if (np == null) {
            np = avgPower;
        }

        entity.setAvgPowerWatts(avgPower);
        entity.setMaxPowerWatts(maxPower);
        entity.setNormalizedPowerWatts(np);

        if (np != null && avgPower != null && avgPower > 0) {
            entity.setVariabilityIndex(toScale(np / (double) avgPower, 3));
        } else {
            entity.setVariabilityIndex(null);
        }

        double movingSec = entity.getMovingDurationSec() != null ? entity.getMovingDurationSec().doubleValue() : 0.0;
        Double workKj = s != null && s.kilojoules() != null ? s.kilojoules() : null;
        if (workKj == null && avgPower != null && movingSec > 0) {
            workKj = (avgPower * movingSec) / 1000.0;
        }
        entity.setWorkKj(workKj != null ? toScale(workKj, 1) : null);

        recomputePowerMetricsForFtp(entity, currentFtpWatts.get());
        if (g != null && g.trainingStressScore() != null && g.trainingStressScore() > 0) {
            entity.setTrainingStressScore(toScale(g.trainingStressScore(), 1));
        }
        if (g != null && g.intensityFactor() != null && g.intensityFactor() > 0) {
            entity.setIntensityFactor(toScale(g.intensityFactor(), 3));
        }
    }

    private void recomputePowerMetricsForFtp(CyclingWorkout entity, int ftp) {
        entity.setFtpWatts(ftp);
        Integer np = entity.getNormalizedPowerWatts();
        if (np == null || ftp <= 0) {
            return;
        }
        double intensityFactor = np / (double) ftp;
        entity.setIntensityFactor(toScale(intensityFactor, 3));
        double movingSec = entity.getMovingDurationSec() != null ? entity.getMovingDurationSec().doubleValue() : 0.0;
        if (movingSec > 0) {
            double tss = ((movingSec * np * intensityFactor) / (ftp * 3600.0)) * 100.0;
            entity.setTrainingStressScore(toScale(tss, 1));
        }
    }

    private Map<String, Object> buildSummary(List<CyclingWorkout> workouts, Double riderWeightKg) {
        double totalDist = 0.0;
        double totalElev = 0.0;
        double maxSingleElev = 0.0;
        double totalMovingSec = 0.0;
        double totalWorkKj = 0.0;
        int totalCalories = 0;
        int totalSuffer = 0;
        double z1 = 0.0, z2 = 0.0, z3 = 0.0, z4 = 0.0, z5 = 0.0;

        List<Double> speeds = new ArrayList<>();
        double maxSpeed = 0.0;
        List<Double> cadences = new ArrayList<>();
        int maxCadence = 0;
        List<Double> hrs = new ArrayList<>();
        int maxHr = 0;
        List<Double> avgPowers = new ArrayList<>();
        List<Double> nps = new ArrayList<>();
        int maxNp = 0;
        List<Double> ifs = new ArrayList<>();
        List<Double> vis = new ArrayList<>();
        List<Double> tsss = new ArrayList<>();
        List<Double> vams = new ArrayList<>();
        int maxVam = 0;

        for (CyclingWorkout w : workouts) {
            totalDist += bdVal(w.getDistanceKm());
            double elev = bdVal(w.getElevationGainM());
            totalElev += elev;
            maxSingleElev = Math.max(maxSingleElev, elev);
            totalMovingSec += bdVal(w.getMovingDurationSec());
            totalWorkKj += bdVal(w.getWorkKj());
            totalCalories += w.getCalories() != null ? w.getCalories() : 0;
            totalSuffer += w.getSufferScore() != null ? w.getSufferScore() : 0;

            z1 += bdVal(w.getZone1Mins());
            z2 += bdVal(w.getZone2Mins());
            z3 += bdVal(w.getZone3Mins());
            z4 += bdVal(w.getZone4Mins());
            z5 += bdVal(w.getZone5Mins());

            addIfPositive(speeds, w.getAvgSpeedKmh());
            maxSpeed = Math.max(maxSpeed, bdVal(w.getMaxSpeedKmh()));
            addIfPositive(cadences, w.getAvgCadenceRpm());
            maxCadence = Math.max(maxCadence, w.getMaxCadenceRpm() != null ? w.getMaxCadenceRpm() : 0);
            addIfPositive(hrs, w.getAvgHrBpm());
            maxHr = Math.max(maxHr, w.getMaxHrBpm() != null ? w.getMaxHrBpm() : 0);
            addIfPositive(avgPowers, w.getAvgPowerWatts());
            addIfPositive(nps, w.getNormalizedPowerWatts());
            maxNp = Math.max(maxNp, w.getNormalizedPowerWatts() != null ? w.getNormalizedPowerWatts() : 0);
            addIfPositive(ifs, w.getIntensityFactor());
            addIfPositive(vis, w.getVariabilityIndex());
            addIfPositive(tsss, w.getTrainingStressScore());
            addIfPositive(vams, w.getVamMh());
            maxVam = Math.max(maxVam, w.getVamMh() != null ? w.getVamMh() : 0);
        }

        Double avgNp = mean(nps);
        Double avgNpWkg = (avgNp != null && riderWeightKg != null && riderWeightKg > 0)
                ? round2(avgNp / riderWeightKg)
                : null;

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalRides", workouts.size());
        summary.put("sourceCounts", countBySource(workouts));
        summary.put("totalDistanceKm", round1(totalDist));
        summary.put("totalElevationGainM", Math.round(totalElev));
        summary.put("maxElevationSingleRideM", Math.round(maxSingleElev));
        summary.put("totalMovingHours", round2(totalMovingSec / 3600.0));
        summary.put("totalWorkKj", round1(totalWorkKj));
        summary.put("totalCalories", totalCalories);
        summary.put("totalSufferScore", totalSuffer);
        summary.put("totalTss", round1(tsss.stream().mapToDouble(Double::doubleValue).sum()));
        summary.put("avgTss", roundNullable(mean(tsss), 1));
        summary.put("avgSpeedKmh", roundNullable(mean(speeds), 1));
        summary.put("maxSpeedKmh", round1(maxSpeed));
        summary.put("avgCadenceRpm", roundNullableInt(mean(cadences)));
        summary.put("maxCadenceRpm", maxCadence > 0 ? maxCadence : null);
        summary.put("avgHrBpm", roundNullableInt(mean(hrs)));
        summary.put("maxHrBpm", maxHr > 0 ? maxHr : null);
        summary.put("avgPowerWatts", roundNullableInt(mean(avgPowers)));
        summary.put("avgNormalizedPowerWatts", roundNullableInt(avgNp));
        summary.put("maxNormalizedPowerWatts", maxNp > 0 ? maxNp : null);
        summary.put("avgNormalizedWattsPerKg", avgNpWkg);
        summary.put("avgIntensityFactor", roundNullable(mean(ifs), 2));
        summary.put("avgVariabilityIndex", roundNullable(mean(vis), 2));
        summary.put("avgVamMh", roundNullableInt(mean(vams)));
        summary.put("maxVamMh", maxVam > 0 ? maxVam : null);
        summary.put("zonesMinutes", Map.of(
                "zone_1", round1(z1),
                "zone_2", round1(z2),
                "zone_3", round1(z3),
                "zone_4", round1(z4),
                "zone_5", round1(z5)
        ));
        return summary;
    }

    private Map<String, Object> toWorkoutDtoMap(CyclingWorkout w, Double riderWeightKg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", w.getId());
        m.put("garminActivityId", w.getGarminActivityId());
        m.put("stravaActivityId", w.getStravaActivityId());
        m.put("source", w.getSource());
        m.put("activityName", w.getActivityName());
        m.put("sportType", w.getSportType());
        m.put("workoutDate", w.getWorkoutDate() != null ? w.getWorkoutDate().toString() : null);
        m.put("workoutTime", w.getWorkoutTime() != null ? w.getWorkoutTime().toString() : null);
        m.put("durationSec", w.getDurationSec());
        m.put("movingDurationSec", w.getMovingDurationSec());
        m.put("distanceKm", w.getDistanceKm());
        m.put("elevationGainM", w.getElevationGainM());
        m.put("avgSpeedKmh", w.getAvgSpeedKmh());
        m.put("maxSpeedKmh", w.getMaxSpeedKmh());
        m.put("avgCadenceRpm", w.getAvgCadenceRpm());
        m.put("maxCadenceRpm", w.getMaxCadenceRpm());
        m.put("avgHrBpm", w.getAvgHrBpm());
        m.put("maxHrBpm", w.getMaxHrBpm());
        m.put("avgPowerWatts", w.getAvgPowerWatts());
        m.put("maxPowerWatts", w.getMaxPowerWatts());
        m.put("normalizedPowerWatts", w.getNormalizedPowerWatts());
        m.put("ftpWatts", w.getFtpWatts());
        m.put("intensityFactor", w.getIntensityFactor());
        m.put("variabilityIndex", w.getVariabilityIndex());
        m.put("trainingStressScore", w.getTrainingStressScore());
        m.put("workKj", w.getWorkKj());
        m.put("vamMh", w.getVamMh());
        m.put("sufferScore", w.getSufferScore());
        m.put("calories", w.getCalories());
        m.put("aerobicTe", w.getAerobicTe());
        m.put("anaerobicTe", w.getAnaerobicTe());
        m.put("gearName", w.getGearName());
        m.put("zone1Mins", w.getZone1Mins());
        m.put("zone2Mins", w.getZone2Mins());
        m.put("zone3Mins", w.getZone3Mins());
        m.put("zone4Mins", w.getZone4Mins());
        m.put("zone5Mins", w.getZone5Mins());
        m.put("avgWattsPerKg", computeWkg(w.getAvgPowerWatts(), riderWeightKg));
        m.put("npWattsPerKg", computeWkg(w.getNormalizedPowerWatts(), riderWeightKg));
        return m;
    }

    private Double resolveLatestRiderWeight() {
        try {
            List<Map<String, Object>> measurements = biometricsService.getRenphoMeasurements();
            if (measurements != null && !measurements.isEmpty()) {
                Object weightObj = measurements.get(0).get("weight");
                if (weightObj instanceof Number num && num.doubleValue() > 0) {
                    return num.doubleValue();
                }
            }
        } catch (Exception ex) {
            log.debug("Renpho weight unavailable for W/kg calculation: {}", ex.getMessage());
        }
        return null;
    }

    private static Map<String, Integer> countBySource(List<CyclingWorkout> workouts) {
        Map<String, Integer> counts = new HashMap<>();
        counts.put(SOURCE_GARMIN, 0);
        counts.put(SOURCE_STRAVA, 0);
        counts.put(SOURCE_BOTH, 0);
        for (CyclingWorkout w : workouts) {
            if (w.getSource() != null) {
                counts.merge(w.getSource(), 1, Integer::sum);
            }
        }
        return counts;
    }

    private static LocalDateTime parseDateTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().replace(' ', 'T');
        if (normalized.endsWith("Z")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        int dotIdx = normalized.indexOf('.');
        if (dotIdx > 0) {
            normalized = normalized.substring(0, dotIdx);
        }
        try {
            return LocalDateTime.parse(normalized);
        } catch (Exception ex) {
            return null;
        }
    }

    private static Double computeSpeedKmh(double distanceKm, Double movingSec) {
        if (distanceKm <= 0 || movingSec == null || movingSec <= 0) {
            return null;
        }
        return distanceKm / (movingSec / 3600.0);
    }

    private static Integer computeVam(Double elevationGainM, Double movingSec) {
        if (elevationGainM == null || elevationGainM < 50.0 || movingSec == null || movingSec < 600.0) {
            return null;
        }
        return (int) Math.round(elevationGainM / (movingSec / 3600.0));
    }

    private static Double computeWkg(Integer watts, Double weightKg) {
        if (watts == null || watts <= 0 || weightKg == null || weightKg <= 0) {
            return null;
        }
        return round2(watts / weightKg);
    }

    private static void addIfPositive(List<Double> target, BigDecimal val) {
        if (val != null && val.doubleValue() > 0) {
            target.add(val.doubleValue());
        }
    }

    private static void addIfPositive(List<Double> target, Integer val) {
        if (val != null && val > 0) {
            target.add(val.doubleValue());
        }
    }

    private static Double mean(List<Double> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    private static double bdVal(BigDecimal bd) {
        return bd != null ? bd.doubleValue() : 0.0;
    }

    private static BigDecimal toScale(double val, int scale) {
        return BigDecimal.valueOf(val).setScale(scale, RoundingMode.HALF_UP);
    }

    private static Integer toPositiveInt(Double primary, Double fallback) {
        Double val = firstPositive(primary, fallback);
        return val != null ? (int) Math.round(val) : null;
    }

    private static Double firstPositive(Double primary, Double fallback) {
        if (primary != null && primary > 0) {
            return primary;
        }
        if (fallback != null && fallback > 0) {
            return fallback;
        }
        return null;
    }

    private static <T> T firstNonNull(T primary, T fallback) {
        return primary != null ? primary : fallback;
    }

    private static String firstNonBlank(String primary, String fallback, String defaultVal) {
        if (primary != null && !primary.isBlank()) {
            return primary;
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback;
        }
        return defaultVal;
    }

    private static double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private static double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }

    private static Double roundNullable(Double val, int digits) {
        if (val == null) {
            return null;
        }
        double factor = Math.pow(10.0, digits);
        return Math.round(val * factor) / factor;
    }

    private static Integer roundNullableInt(Double val) {
        return val != null ? (int) Math.round(val) : null;
    }
}
