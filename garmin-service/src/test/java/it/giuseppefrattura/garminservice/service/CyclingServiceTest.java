package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.client.GarminProxyClient;
import it.giuseppefrattura.garminservice.client.StravaClient;
import it.giuseppefrattura.garminservice.dto.ActivityDto;
import it.giuseppefrattura.garminservice.dto.ActivityDto.ActivityTypeDto;
import it.giuseppefrattura.garminservice.dto.HrZoneDto;
import it.giuseppefrattura.garminservice.dto.StravaActivityDto;
import it.giuseppefrattura.garminservice.model.CyclingWorkout;
import it.giuseppefrattura.garminservice.repository.CyclingWorkoutRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings({"unchecked", "null"})
class CyclingServiceTest {

    @Mock
    private GarminProxyClient garminProxy;

    @Mock
    private StravaClient stravaClient;

    @Mock
    private CyclingWorkoutRepository repository;

    @Mock
    private BiometricsAnalyticsService biometricsService;

    private CyclingService service;

    @BeforeEach
    void setUp() {
        service = new CyclingService(garminProxy, stravaClient, repository, biometricsService, 200);
    }

    @Test
    void syncMergesGarminAndStravaWithinFiveMinutesAndKeepsDistinctRides() {
        ActivityDto garminRide = new ActivityDto(
                1001L,
                "Fondo Colline",
                new ActivityTypeDto("road_biking"),
                "2026-11-20 08:30:00",
                5400.0,
                1120,
                148,
                176,
                3.4,
                1.2,
                5200.0,
                42000.0,
                750.0,
                8.08,
                15.0,
                82.0,
                112.0,
                null,
                null,
                null,
                null,
                null
        );

        StravaActivityDto matchingStravaRide = new StravaActivityDto(
                9001L,
                "Morning Gravel",
                "Ride",
                "GravelRide",
                "2026-11-20T08:33:00Z",
                42100.0,
                5200,
                5400,
                760.0,
                8.10,
                15.2,
                83.0,
                205.0,
                610,
                220,
                1066.0,
                true,
                true,
                149.0,
                177.0,
                92,
                null,
                "b123",
                false
        );

        StravaActivityDto stravaOnlyZwift = new StravaActivityDto(
                9002L,
                "Zwift Watopia",
                "VirtualRide",
                "VirtualRide",
                "2026-11-21T18:00:00Z",
                30000.0,
                3600,
                3600,
                250.0,
                8.33,
                11.0,
                90.0,
                210.0,
                450,
                220,
                756.0,
                true,
                true,
                155.0,
                179.0,
                65,
                820.0,
                "b456",
                true
        );

        when(garminProxy.getActivitiesByDate(anyString(), anyString(), eq("cycling")))
                .thenReturn(List.of(garminRide));
        when(garminProxy.getHrZones(1001L)).thenReturn(List.of(
                new HrZoneDto(1, 300.0),
                new HrZoneDto(2, 2400.0),
                new HrZoneDto(3, 1800.0),
                new HrZoneDto(4, 600.0),
                new HrZoneDto(5, 100.0)
        ));
        when(stravaClient.isConfigured()).thenReturn(true);
        when(stravaClient.getCyclingActivities(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(matchingStravaRide, stravaOnlyZwift));
        when(stravaClient.resolveGearName("b123")).thenReturn("Canyon Grail");
        when(stravaClient.resolveGearName("b456")).thenReturn("Kickr Bike");
        when(repository.findByGarminActivityId(anyLong())).thenReturn(Optional.empty());
        when(repository.findByStravaActivityId(anyLong())).thenReturn(Optional.empty());
        when(repository.save(any(CyclingWorkout.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> result = service.syncCyclingWorkouts(7, 220);

        assertEquals("success", result.get("status"));
        Map<String, Object> data = (Map<String, Object>) result.get("data");
        assertEquals(1, data.get("garminFetched"));
        assertEquals(2, data.get("stravaFetched"));
        assertEquals(1, data.get("mergedCount"));
        assertEquals(2, data.get("savedCount"));
        assertEquals(220, data.get("ftpWatts"));

        ArgumentCaptor<CyclingWorkout> captor = ArgumentCaptor.forClass(CyclingWorkout.class);
        verify(repository, times(2)).save(captor.capture());

        CyclingWorkout merged = captor.getAllValues().get(0);
        assertEquals("BOTH", merged.getSource());
        assertEquals(1001L, merged.getGarminActivityId());
        assertEquals(9001L, merged.getStravaActivityId());
        assertEquals("Fondo Colline", merged.getActivityName());
        assertEquals("Canyon Grail", merged.getGearName());
        assertEquals(new BigDecimal("42.00"), merged.getDistanceKm());
        assertEquals(new BigDecimal("40.00"), merged.getZone2Mins());
        assertEquals(220, merged.getNormalizedPowerWatts());
        assertEquals(new BigDecimal("1.000"), merged.getIntensityFactor());
        assertEquals(new BigDecimal("1.073"), merged.getVariabilityIndex());
        assertEquals(92, merged.getSufferScore());
        assertEquals(519, merged.getVamMh());

        CyclingWorkout stravaOnly = captor.getAllValues().get(1);
        assertEquals("STRAVA", stravaOnly.getSource());
        assertEquals(9002L, stravaOnly.getStravaActivityId());
        assertEquals("Zwift Watopia", stravaOnly.getActivityName());
        assertEquals("Kickr Bike", stravaOnly.getGearName());
        assertEquals(new BigDecimal("100.0"), stravaOnly.getTrainingStressScore());
    }

    @Test
    void updateFtpRecalculatesMetricsAndOverviewIncludesRenphoWeight() {
        CyclingWorkout existing = new CyclingWorkout();
        existing.setId(1L);
        existing.setSource("STRAVA");
        existing.setStravaActivityId(777L);
        existing.setActivityName("Tempo Climb");
        existing.setWorkoutDate(LocalDate.of(2026, 11, 20));
        existing.setWorkoutTime(LocalTime.of(9, 0));
        existing.setMovingDurationSec(new BigDecimal("3600.00"));
        existing.setDistanceKm(new BigDecimal("32.50"));
        existing.setElevationGainM(new BigDecimal("820.0"));
        existing.setAvgPowerWatts(230);
        existing.setNormalizedPowerWatts(250);
        existing.setFtpWatts(200);

        when(repository.findAllByOrderByWorkoutDateDescWorkoutTimeDesc()).thenReturn(List.of(existing));
        when(repository.save(any(CyclingWorkout.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stravaClient.isConfigured()).thenReturn(true);
        when(biometricsService.getRenphoMeasurements()).thenReturn(List.of(Map.of("weight", 70.0)));

        Map<String, Object> overview = service.updateFtp(250);

        assertEquals(250, overview.get("ftpWatts"));
        assertEquals(70.0, overview.get("riderWeightKg"));
        assertEquals(3.57, overview.get("ftpWattsPerKg"));
        assertEquals(new BigDecimal("1.000"), existing.getIntensityFactor());
        assertEquals(new BigDecimal("100.0"), existing.getTrainingStressScore());

        List<Map<String, Object>> workouts = (List<Map<String, Object>>) overview.get("workouts");
        assertEquals(1, workouts.size());
        assertEquals(3.57, workouts.get(0).get("npWattsPerKg"));
        assertEquals(3.29, workouts.get(0).get("avgWattsPerKg"));
    }
}
