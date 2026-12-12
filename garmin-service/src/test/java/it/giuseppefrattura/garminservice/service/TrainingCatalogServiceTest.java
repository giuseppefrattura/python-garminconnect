package it.giuseppefrattura.garminservice.service;

import it.giuseppefrattura.garminservice.client.OpenMeteoClient;
import it.giuseppefrattura.garminservice.model.CyclingWorkout;
import it.giuseppefrattura.garminservice.model.FitnessChallenge;
import it.giuseppefrattura.garminservice.repository.CyclingWorkoutRepository;
import it.giuseppefrattura.garminservice.repository.FitnessChallengeRepository;
import it.giuseppefrattura.garminservice.repository.FoodLogEntryRepository;
import it.giuseppefrattura.garminservice.repository.GymMachineRepository;
import it.giuseppefrattura.garminservice.repository.StrengthWorkoutRepository;
import it.giuseppefrattura.garminservice.repository.StrengthWorkoutSetRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TrainingCatalogServiceTest {

    private GymMachineRepository machineRepository;
    private FitnessChallengeRepository challengeRepository;
    private StrengthWorkoutRepository strengthRepository;
    private StrengthWorkoutSetRepository setRepository;
    private CyclingWorkoutRepository cyclingRepository;
    private FoodLogEntryRepository foodRepository;
    private OpenMeteoClient meteoClient;
    private TrainingCatalogService service;

    @BeforeEach
    void setUp() {
        machineRepository = mock(GymMachineRepository.class);
        challengeRepository = mock(FitnessChallengeRepository.class);
        strengthRepository = mock(StrengthWorkoutRepository.class);
        setRepository = mock(StrengthWorkoutSetRepository.class);
        cyclingRepository = mock(CyclingWorkoutRepository.class);
        foodRepository = mock(FoodLogEntryRepository.class);
        meteoClient = mock(OpenMeteoClient.class);
        service = new TrainingCatalogService(
                machineRepository, challengeRepository, strengthRepository,
                setRepository, cyclingRepository, foodRepository, meteoClient);
    }

    @Test
    void exerciseLibraryFiltersAndMergesDbExercises() {
        doReturn(List.of("Custom Cable Fly", "Panca Piana Bilanciere"))
                .when(setRepository).findDistinctExerciseNames();

        var chest = service.searchExerciseLibrary("Chest", null);
        assertTrue(chest.stream().anyMatch(e -> e.name().equals("Panca Piana Bilanciere")));

        var searched = service.searchExerciseLibrary("ALL", "custom cable");
        assertEquals(1, searched.size());
        assertEquals("DB", searched.get(0).source());
    }

    @Test
    void challengesComputeCyclingProgressAndValidateWeatherCoordinates() {
        FitnessChallenge chal = new FitnessChallenge();
        chal.setId(1L);
        chal.setTitle("100 km in bici");
        chal.setMetricType("CYCLING_KM");
        chal.setTargetValue(new BigDecimal("100"));
        chal.setManualProgress(BigDecimal.ZERO);
        chal.setStartDate(LocalDate.of(2026, 12, 1));
        chal.setEndDate(LocalDate.of(2026, 12, 31));

        CyclingWorkout ride = new CyclingWorkout();
        ride.setWorkoutDate(LocalDate.of(2026, 12, 10));
        ride.setDistanceKm(new BigDecimal("42.5"));

        doReturn(List.of(chal)).when(challengeRepository).findAllByOrderByEndDateDescIdDesc();
        doReturn(List.of(ride)).when(cyclingRepository).findAllByOrderByWorkoutDateDescWorkoutTimeDesc();
        doReturn(List.of()).when(strengthRepository).findAllByOrderByWorkoutDateDescWorkoutTimeDesc();

        List<Map<String, Object>> list = service.getChallenges();
        assertEquals(42.5, list.get(0).get("effectiveValue"));
        assertEquals(43, list.get(0).get("progressPct"));

        assertThrows(IllegalArgumentException.class, () -> service.getWeather(95.0, 9.0, LocalDate.now()));
    }
}
